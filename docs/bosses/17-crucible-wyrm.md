# The Crucible Wyrm

**Rung / act / level band:** Reach boss, between rungs 9 and 10 (any order with the Escapement, the Arc Tyrant and
the Prism Choir) / Act 10, the Kiln / levels 85–95 (the Wyrm is level 92). **Fight:** 6.5 minutes (5 for a skilled
group, 8 for a scraping win), 3 phases (Dissonant changes the third). **Status:** new.
**Signature verb:** ride it. It can only be hurt with its back out of the glass, and it only shows its back to throw
someone off, so the group boards it at a breach, runs its beads breaking them while it swims, and gets off before it
dives.

## Who it is

When the heat star fell through the world it did not cool. It sank into the glass it had melted and lay there, and
the glass that touched it never set: it grew a body, bead by bead, the way a gather grows on a blowpipe. The old
order found the Kiln and anchored forges on its sea to draw the heat off, and the Wyrm has been breaking them ever
since, because every forge is a mouth drinking from it. It wears the Key of Heat in its throat like a stone in a
bead. (Ledger margin, beside the harbour plan: "It cannot be cut in the glass. Nothing can. Get on its back; it will
come up to throw you off.")

## Summon and arena

**Where.** The Crucible, the glass-rimmed basin of the Glassmelt's keeper's hall (no citadel shield or mid-boss; cut
under the lean Reach redraft, #2286 / #3303).

**Summon.** A **Starfire lure**: a bead of kiln glass on a Pyrrhium hook. Cast it from the Casting Stone at the end of
the Strand's pier with a Pyrrhium rod (one hangs beside the stone, so nobody needs their own). The line runs out, the
reel spins, and the intro runs for 100 ticks: a fin line circles the basin once, the head rises at the centre and looks
at the pier, and it dives. No damage either way during the intro. The rod only casts the lure; the fight never uses it.

**Shape.** A round basin, radius 36 (73 across), inside the hall's sea wall (basalt brick, 12 high).

| Feature | Where | Size | What it is |
| --- | --- | --- | --- |
| Glass sea | Whole basin | 6 deep; surface at y 0 | Tinkers molten glass. Deep glass burns 10% a second (legs first, through Exile Core's limbs) and you sink slowly; chain ladders hang on every deck side |
| Shallows | Along the Strand's seaward edge | 3 wide, 1 deep | Pyrrhium boots wade it at full speed; without them it burns 4% a second |
| The Strand | South crescent, wall to radius 24 | 12 deep at its middle, tapering to 4 | Cooled cracked glass (Ember Steppe stone), a few waist-high slag rocks. Never sinks in Standard |
| Forge decks | Radius 20 at 270°, 315°, 45°, 90° (W, NW, NE, E) | 9×9, 2 above the glass | Iron decking around a cold forge (3×3, cover). Each hangs from two anchor chains and an anchor bell |
| Catwalks | Strand–W, W–NW, NW–NE, NE–E, E–Strand | 1 wide, chain-hung planks | The ring path between decks. They go down with their deck in phase 2 |
| Sea gate | North wall, 0° | 7 wide, 5 high grate | Where the Wyrm runs for in the last ride. It never opens |

**Arena rule.** The Wyrm cannot be hurt while a bead is in the glass (hits on it hiss and show a "no damage" spark).
It keeps its back out of the glass only while someone rides it, and every bead above the glass takes full damage from
anyone, rider or not: riders open the window, and players on the decks shoot into it as it passes. Beads in the air
during a breach take 20%, so nobody is idle between rides.

**Placed blocks.** A block placed on or in the glass melts in 40 ticks (it glows, then sinks). A block placed on a
deck or the Strand crumbles after 200 ticks, and any breach or lunge breaks it at once. Nothing can be placed on the
Wyrm. You can drop a step to climb out of the glass, never a bridge or a bunker.

**Pillaring, digging, flying.** Decks, catwalks, the Strand and the wall are unbreakable while the fight runs. The air
above the sea is a heat column: more than 10 blocks above the glass, Exile Core's radiant heat climbs to 5% a second
after 40 ticks of shimmer at the screen's edge (Exile Tinkers wings work, they just cannot hover high). Hiding gains
nothing anyway: nothing is hurt in the glass, and the Wyrm only comes up to strike or to carry a rider.

**Leash.** The Wyrm cannot leave the basin. If no player is within 48 blocks of the basin's centre for 200 ticks, it
sinks (any rider is shrugged off onto footing, see the catch; cracks stay), and it heals 1% of max health a second
until someone returns. Hollow seals the citadel gate behind the group until the fight ends.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: heavy, as this plan has it.** Its breaches and
lunges break placed blocks at once, and in phase 2 the decks go down with their chains and catwalks (its own attack).
The Strand, wall and sea gate are never broken; the beach lunge leaves its lane blistered and glowing for the rest of
the fight, look only. **At rest** it lies coiled under the glass at the basin's centre, its glow pulsing through the
surface. **In the fight** its wake glows: the glass it swims through stays bright and boiling for 60 ticks, so its
path under the surface reads. It never sets solid, so the wake is no bridge.

## Model

**Silhouette:** a sea serpent made of glowing glass beads strung on iron collars, each collar with two lugs like a
pot's handles; a crucible for a head, its pouring lip for a snout and a slag jaw beneath; a thin glass dorsal fin on
every bead and a paddle of glass for a tail. **Size:** about 44 blocks long, 2 blocks thick, the head 3 long.

**Multipart, and why.** One host entity (the head, which carries the boss bar, AI and synced state) and 20
`PartEntity` segments (18 beads, 2 tail pieces), as vanilla's dragon does. A 44-block body that coils, arcs and
carries riders cannot be one box hierarchy with honest hitboxes, and each bead needs its own hitbox, its own walkable
top and its own state (whole, cracked, spent, above the glass). Segments follow the head's path at a 2-block pitch
(`SegmentChain`, below). One renderer draws the head model, then the bead and tail models at each part's interpolated
position and path tangent.

**Head** (`CrucibleWyrmHeadModel`, sheet 256×128, pivot at the head's centre on its underside):

| Part | Box (W×H×L px) | Pivot / offset | Notes |
| --- | --- | --- | --- |
| skull | 40×28×36 | root | The crucible bowl; kiln-red glass over a blackened iron rim |
| spout | 28×8×12 | front top (0, −28, −18) | The pouring lip, the snout |
| jaw | 32×6×20 | hinge (0, −6, −14) | Slag; opens 35° to spit, 45° to breathe |
| throat | 24×16×1 | inside, behind the jaw | Glow; brightens in every mouth tell |
| key | 6×6×6 | in the throat | The Key of Heat; glow white-gold; seen when the jaw opens |
| eyes | 6×4×1 ×2 | front of skull, ±11 | Glow white-gold |
| crest | 4×16×32 | top centre | Translucent glass, glow edge in four stages (the ride's time left); flares in the bubble tell |
| collar | 44×32×4 | back of skull | Blackened iron |
| lugs | 4×6×6 ×2 | collar sides, ±22 | Handholds; glow overlay only while boardable |

**Bead** (`CrucibleWyrmBeadModel`, sheet 256×128, pivot at the bead's centre underside; pitch 32 px):

| Part | Box (W×H×L px) | Notes |
| --- | --- | --- |
| shell | 32×32×24 | Translucent kiln glass; three crack stages by texture; hidden when spent |
| core | 24×24×18 | Glow molten orange inside the shell; when spent, unlit slag-black and the only part drawn |
| collar | 36×36×4 | Blackened iron band at the bead's front |
| lugs | 4×8×8 ×2 | Collar sides, ±18; glow overlay while boardable |
| neck | 12×12×4 | Glow; the molten link in the 4 px gap to the next bead; its hitbox bridges the gap so the back is one walkable ridge |
| fin | 2×10×16 | Translucent dorsal fin; the fin line you see cutting the glass. Folds flat while ridden; leans and glows in the roll tell |

**Tail** (`CrucibleWyrmTailModel`, sheet 128×64): tail_a 24×24×20, tail_b 16×16×16 (pivot at tail_a's back), fluke
2×24×20 (vertical glass paddle, glow edge, pivot at tail_b's back).

**Hitboxes** match the boxes: head 2.5×1.75 blocks, whole bead 2.0×2.0 (its top face is the walking surface), spent
bead 1.5×1.5 (the core), tail 1.5 and 1.0. **Palette** (kiln red, per the style guide's Act 10 row): deep glass
#8C1F14 and #C8361C, molten core #F07A1E, white-gold heat #FFE6A8, blackened iron #2A2522, slag #3B2A22, set glass
#4A1A1E. No Resonance blue anywhere on it. **Glow layer** (`crucible_wyrm_glow.png`): cores, necks, throat, key, eyes,
crest and fluke edges, lugs (overlay toggled by synced state). A spent bead's glow fades over 20 ticks, so the Wyrm
visibly darkens from white to dark red as the fight goes on.

```
      crest                                         fin   fin   fin
   ___/\___  collar  bead     bead     bead        _|_   _|_   _|_        fluke
  /spout   \ |o|  (=====)  (=====)  (=====) ...  (===) (===) (===)  [==]<|
  \__jaw___/ lug    neck     neck     neck                          tail
```

## Animations

Server-driven: entity events from 70 (this entity's own id space) and synced data: `PHASE` (int), `STATE` (int:
submerged, surfaced, breaching, boardable, ridden, diving, coiled, beached, last_ride, dying), `RIDE` (0-100, the
ride's time left, drawn as the crest's four glow stages), `BEADS` (one long: 2 bits of crack stage × 18 beads in bits
0-35, an above-the-glass flag per bead in bits 36-53), `HOLDS` (int mask of glowing lugs).

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| swim | `STATE` submerged/surfaced | loop | Procedural sine down the chain (each bead's phase offset 0.35 rad), fins sway ±8° |
| ride | `STATE` ridden/last_ride | loop | The same sine at a quarter amplitude so the back stays walkable; fins flat; crest stages follow `RIDE` |
| breach | event 70 | 40 tell + 20 | Head pitches up 60°, jaw shut; the chain follows the arc path |
| spit | event 71 | 20 tell + 6 | Jaw opens 35°, throat glow rises 3 steps, head recoils 4 px on each glob |
| blow | event 72 | 30 tell | Jaw shut, crest flares and vibrates ±4°, spout tips up 20° |
| dive_tell | event 73 | 15 | Every bead's glow flashes white; lugs rattle ±10°; the crest goes dark |
| dive | event 74 | 20 | Beads pitch down 30° one after another from tail to head and sink |
| tail_lash | event 75 | 30 tell + 10 | tail_a, tail_b and fluke rise 60° and slam to +20° |
| shatter | event 76 (bead index in a follow-up packet) | 10 | Shell hidden, core goes dark, glass burst |
| kiln_breath | event 77 | 30 inhale + 40 | Jaw opens 45°, throat glow pulses every 5 ticks |
| beach_lunge | event 78 | 40 tell + 20 | Head low and forward, jaw open 20°, the chain slides along the lunge lane |
| flinch | event 79 | 8 | Head snaps back 15°, jaw shuts; cancels a mouth tell |
| final_set | event 80 | 60 | The head's glow drains, the jaw falls open on the key, the chain stops dead |
| roll | event 81 | 20 tell + 20 | Fins rise, lean 30° to one side and glow; then the beads roll 90° that way and back |
| shrug | event 82 (bead index in a follow-up packet) | 6 | The fin under a stranded rider snaps up 40° |
| gate_ram | event 83 | 30 tell + 10 | Head lowers 20°, jaw shut, then drives 2 blocks into the grate |
| coil | `STATE` coiled | loop | Positions only (the path is a ring); fins flat |

## Attacks

Damage is a share of an on-band player's health. Rules for every phase: the same tell is always the same attack; at
most two tells are live at once in phase 1 and three in phases 2 and 3; no attack ever knocks a player toward the glass
(every knockback vector points to the deck's or the Strand's centre, or straight up); the Wyrm never leaves a rider in
the glass (see the catch); a player who has just been knocked down or shrugged off gets a 20-tick grace window from new
hits. Nothing hits above 35%.

**The ride (every phase).** After a breach or a coil, the lugs of the beads nearest footing glow for 40 ticks (the
boarding window; `wyrm.boardable`, a bright ring like struck glass): step or jump onto a lit bead. Once anyone is
aboard it swims a ride, a lap of the basin at 0.25 blocks a tick with its back 1 block out of the glass, past the decks
and rafts. Standing on its back carries you with it (`RideSurface`), and you can run its length at a sprint: the necks
bridge the gaps and the fins lie flat. The crest shows the ride's time left in four glow stages: phase 1 rides last
160 ticks, phase 2 120, phase 3 100, a coil's ride 200. A ride with nobody left aboard ends at once.

**The dive.** When the crest's last stage goes out, every bead flashes white and the lugs rattle (`wyrm.dive_tell`, a
deep glass gong, 15 ticks); then it sinks from tail to head over 20 ticks. It only starts the dive tell on a stretch of
its lap alongside footing (a deck, a raft or the Strand), and the beads nearest that footing light up as the way off,
one jump away. The crest's stages are the long warning; the white flash is the last one.

**The catch.** Anyone still aboard when their bead goes under, or standing through a roll, is shrugged off: the fin
under them flicks them up and onto the nearest footing (never the glass, never a deck whose bell is ringing), for 10%
and the 20-tick grace window. Getting off late costs a tenth of your health, never your life.

**Beads.** 18 beads each hold 5% of max health (90%); the head holds the last 10%. A bead shatters when its 5% is
spent, and damage on a bead that went under stays on it (its crack stage shows it), so no ride is wasted. A shattered
bead's shell bursts off and its dark core stays in the chain: the Wyrm keeps its length, but its glow dwindles bead by
bead, which is the fight's progress read.

### Phase 1: the hunting sea (100% to 65%)

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Breach | The glass beside a deck bulges white in a 3.5-block ring and a 3-wide lane of seams glows across the deck; `wyrm.breach_tell`, a rising glass ting. 40 | It bursts from the ring and arcs over the deck along the lane, 3-5 blocks up, then lies along the deck's edge with its lugs lit: the boarding window | Step out of the lane; then board it | 30%, thrown up 1 block |
| Glass spit | The head surfaces 15-25 blocks out, rears, jaw opens, throat brightens; `wyrm.spit_tell`, a gargle. 20 | Three globs at one player (a rider first, if any), spread 2.5 blocks apart; each leaves a 2×2 hot puddle for 100 ticks (on its back, the puddle cools in 20) | Strafe, or run along its back; hitting the head for 2% of max health in the tell flinches it and cancels the spit | 12% a glob; puddle 5% a second |
| Roll (while ridden) | Every fin rises and leans to one side, glowing; `wyrm.roll_tell`, a long glass creak like a bending pane. 20 | It rolls 90° that way for 20 ticks and rights itself | Crouch until it rights itself: crouching riders hold on; anyone standing is shrugged off (the catch) | 10% (the catch) |
| Wake slop | A fin line streaks toward a deck, hissing, 30 ticks ahead of the head | As it passes within 3 blocks, molten glass slops over that deck's outer 2 rings for 40 ticks | Get to the deck's middle 5×5 | 15% and 3 s of fire |
| Tail lash | Between rides: the tail rises from the glass beside the deck with the most players; `wyrm.tail_tell`, a low chain rattle. 30 | It slams a 3-wide strip across the deck (marked by glow on the decking as it rises) | Leave the strip | 25% |

While it is ridden the head is still free: it turns and spits at riders. Guards on the decks protect them by flinching
it, and shoot the beads as the lap passes them.

**To phase 2.** At 65%, it gives the dive tell wherever it is and any riders step off or are caught. It dives, and for
100 ticks nothing attacks: the sea brightens from orange to white, bubbles everywhere, the black sky lights red
(`wyrm.boil`, a rising roar), and the first forge's anchor bell begins to ring.

### Phase 2: the sea boils (65% to 30%)

**The arena changes.** Two forges sink, in a fixed order shown by their bells: the NW deck from 30 s into the phase,
the E deck from 90 s. Each bell rings for 200 ticks and its chains snap one by one, then glass creeps over the deck
from the edges in, one ring every 60 ticks (300 ticks until awash), taking its catwalks with it. The Wyrm never
breaches at, coils on or dives beside a deck whose bell is ringing. **Shell rafts:** each bead shattered throws its
shell into the glass beside the body as a 3×3 raft of set glass that holds for 900 ticks (three crack stages in its
last 300). A raft is footing: a place to board from, step off onto, and be caught onto. Breaking the Wyrm builds the
arena you need.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Twin breach | Two breach rings and lanes at once, on two different decks or rafts; the second lands 20 ticks after the first | As Breach, twice; either one opens a boarding window | Read both lanes; the second is always on another deck | 30% each |
| Blown bubble | The head surfaces, jaw shut, crest flares; `wyrm.blow_tell`, a glassblower's rising whistle. 30 | A 3-block bubble of molten glass floats at one player at 0.15 blocks a tick; bursts after 120 ticks or on contact, 4-block radius | Pop it early with any hit (it bursts where it is); or outwalk it, along its back if you are riding | 20% |
| Coil | A fin line circles a deck twice, closing. 40 | The Wyrm rings the deck with its body (radius 6) and constricts to radius 3 over 100 ticks; inside, radiant heat 5% a second; touching the body's side 20% | Every lug in the ring glows: step up onto its back and it uncoils into its longest ride (200 ticks); or leave by the gap where the tail meets the head (2 wide, lit) | 5%/s, 20% |
| Roll, Wake slop, Tail lash | As phase 1 | As phase 1 | As phase 1 | As phase 1 |

**Adds.** From phase 2, two slagback crabs climb aboard after each boarding (see Adds); they go for the beads.

**To phase 3.** At 30%, the dive tell; then the two remaining forges' bells ring together for 200 ticks, and both go
awash over 300 ticks. For those 500 ticks the Wyrm attacks only with bubbles, so every player has time to reach the
Strand. Every floating raft drifts ashore and stands up on the Strand as a 3×3×2 slab of set glass: cover for phase 3.

### Phase 3: the strand (30% to 0%)

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Beach lunge | A 3-wide lane up the Strand blisters and glows from the shallows inland, 12 blocks long; `wyrm.lunge_tell`, a crackle like fat in a pan. 40 | The head slides up the lane, then lies beached 60 ticks with its lugs glowing. Board it from the Strand and it rides the shallows along the Strand's edge, the Strand always one step off | Leave the lane; then board it | 35% |
| Kiln breath | Jaw opens 45°, the air shimmers, `wyrm.breath_tell`, a bellows' inhale. 30 | A 60° cone of radiant heat 14 blocks long for 40 ticks, through Exile Core's climate | Stand behind a shell slab or a slag rock; kiln-glaze lining halves it; riders are behind its head, outside the cone | 8% a second |
| Blown bubble | As phase 2; two at once | As phase 2 | As phase 2 | 20% |
| Roll | As phase 1 | As phase 1 | As phase 1 | 10% |
| Tail lash | From the shallows, across the Strand | As phase 1 | As phase 1 | 25% |

**The last ride (10%).** See The memorable moment.

## The memorable moment

**The last ride.** At 10%, with only the head's glow left, the Wyrm beaches along the whole seaward edge of the
Strand and every lug on its body lights at once for 60 ticks: the only time all four players can board it together.
Then it runs for the sea gate in the north wall with the group on its back, a 200-tick swim straight across the
basin. As the head passes, the glass on either side of its path sets into a 2-wide shelf of dark glass, so a causeway
grows beside the body all the way to the gate and there is footing one step to the side of every bead. Nothing else
attacks; it rolls every 50 ticks (the same 20-tick fin tell), and the riders run the dark beads up the chain to the
head, the only part that can still be hurt, and break it at full damage while the ride lasts. At the gate it rams the
grate (`wyrm.gate_ram_tell`, iron grinding, 30 ticks; crouch to hold on, as for a roll) and the basin shakes. If the
head still stands after the ram, it gives the dive tell: the riders sidestep onto the shelves (or are caught onto
them), it dives, it goes back to phase 3's attacks for 30 s, and the shelves hold 400 ticks for the walk home before
they crumble; then it beaches for another last ride, its head's damage kept. When the head shatters, wherever it is,
the Wyrm stops dead (`wyrm.final_set`, a long crackle like a frozen lake), the key drops from its open jaw, and the
glass sets around it: a dark glass serpent lying between its shelves, a causeway into the sea, placed as blocks, that
the group walks home along and can mine for kiln glass or leave as the Kiln's monument.

**How it is built.** A `last_ride` state on the host, `RideSurface` carrying the whole group, `SegmentChain` along a
fixed path from the Strand to the gate, and a block-placer that writes the shelves beside the head's path as it swims,
crumbles them if the ride fails, and writes the body's final path as set kiln glass (about 160 blocks) when the head
dies.

## Difficulty and fairness

**A first attempt.** A new group spends phase 1 learning that hitting it in the glass does nothing and that a riderless
Wyrm never shows its back, stands through its first rolls, stays aboard past the white flash and gets shrugged off, and
loses a rider or two to a spit nobody flinched. Most first groups reach phase 2 with half-cracked beads and fall apart
there: someone boarding stands in the second lane of a twin breach, the group is on the NW deck when its bell has been
ringing for 150 ticks, or nobody has broken enough beads to have rafts when the second forge goes. A group that reaches
the last ride usually loses it once, standing through a roll at the gate and spending the ride walking home.

**Mastery.** A skilled group calls roles ("two up, two guard"), crouches on every fin glow, steps off on the crest's
last stage rather than the white flash, boards from the Strand or a raft so its laps pass footing, and breaks a bead
every 3 s of a ride while the guards flinch every spit. It takes visibly less damage (most phase 1 damage is a choice to
stand in a lane or stay aboard) and finishes a phase in two or three rides instead of five.

**Why each death is your own.** Every attack has a tell of 15 to 40 ticks on the deck, glass or back you are standing
on, and every tell has a sound; the breach, coil and lunge are drawn on the floor before they land, and a ride's end is
shown twice, by the crest's stages and then the white flash. Hitboxes are the drawn boxes, and the walkable back is the
beads' top faces. Deep glass kills slowly (10% a second, with ladders on every side), no attack pushes anyone into it,
and the Wyrm never drops a rider in it: a missed roll or a late dive costs 10% and lands you on footing with a grace
window. You only fall in by your own step. Forges sink on a bell everyone hears for 200 ticks before the glass even
starts to creep. No attack punishes only melee (every damage window is open to both: beads above the glass take full
damage from riders and deck shooters alike, airborne beads 20%, and the head's flinch takes any hit), and none punishes
only range (spits and bubbles go for whoever they target).

**One and eight players.** Health scales by ×(1 + 0.75 × (players − 1)). A ride needs one rider at any size: solo rides
alone, its laps run closer to the decks, and the head never spits at a lone rider. Eight crowd its back, about one
rider to every two beads. Crabs cap at one per player; twin breaches become triple from six players, each on its own
deck, raft or stretch of the Strand.

**The hardest combination and its way out.** Phase 2: a twin breach, a bubble coming at a rider, and a crab clacking
toward a bead while it is ridden. The way out: the second breach is always on another deck, so the first lane's players
can stay; any hit pops the bubble where it is, from a deck or from its back; the crab clacks for 20 ticks before it
clamps; and a rider can always step off at the next footing it passes (losing the ride, never health). In phase 3, a
lunge lane through cover while a breath is charging: the lunge lane never crosses more than one shell slab, every slab
has two sides, and boarding the beached head puts you behind the breath.

## Adds

**Slagback crabs** (the Kiln's own mob, Systema name *Scoriocancer vitrivorus*). Phase 2 and 3: two climb from the
glass onto its back after each boarding, cap one per player alive. 30 health-equivalent of a Kiln mob; they walk along
its back to the nearest unspent bead, raise their claws and clack for 20 ticks (`slagback.clack`), then clamp onto it:
a clamped bead takes no damage until its crab dies. They pinch riders for 8% otherwise, never a shove. Model: shell
14×6×12 px, two claws 5×4×6, six legs 1×4×1; uses the Reach mob's model as-is, with a bead-clamping goal added only in
this arena.

## Resonance modes

**Dissonant** (changes phase 3, "the tide"): from 25%, the Strand shrinks: one row of the seaward edge goes to shallow
glass every 60 s (12 deep to 6 at most), through the same awash spread as the forges. A new attack, **cullet rain**:
the Wyrm breaches straight up 25 blocks (40-tick tell, its whole length rising; it never does this with a rider aboard)
and bursts its spent shells into a fall of glass shards; 12 circles, 2 blocks across, glow on the Strand 40 ticks
before each lands, 15% each. In the last ride, rolls come in pairs (two fin glows 10 ticks apart, the same tell twice).
Adrenaline is on: its burst dodge passes through a lunge or breach lane. **Modifier drop:** *Gaff* (Tinkers, Dissonant
only): a melee hit on a target moving away from you pulls it 1.5 blocks back toward you, once per 40 ticks per target.

**Hollow** learns one counter: **fight from the Strand and it beaches there.** If more than half the group's time in the
last 60 s was on the Strand, its breaches become beach lunges along the Strand, each with the same 40-tick blister
tell. The arena seals.

## Drops

- **Key of Heat** (first kill per world): one of the four keys for the Stellar Cannon. Repeat kills drop a Starfire
  lure instead, so the next fight costs less.
- **Wyrmglass** (Tinkers head material): trait **Tether**: a hit marks the target with a glowing line for 60 ticks, and
  it cannot move more than 6 blocks from where it was struck. Its one role is holding a foe on the line. 4-6 ingots
  first kill, 2-3 repeat.
- **Wyrm core** (trophy construct core, Summoning, from `docs/progression/combat-classes.md`): a construct that swims
  through stone and surfaces under foes.
- **Gems:** one ancient Apotheosis gem first kill; repeat, 30% ancient, otherwise mythic.
- **Coins and tokens:** 6-10 platinum coins (Exile Core), 8-12 Kiln beads (the Reach's token).
- **The monument:** the set body and its shelves in the basin, about 360 blocks of kiln glass for whoever mines it.

## Sound

All `exile_frontier:boss.crucible_wyrm.*` unless noted. **swim**: a low drone like a wet finger on a glass rim.
**breach_tell**: a rising glass ting. **breach**: a huge slosh and a roar through glass. **boardable**: a bright ring
like struck crystal. **ride**: a glassy hum under the riders' feet that quickens as the crest dims. **spit_tell**: a
gargle. **spit**: three wet pops. **blow_tell**: a glassblower's rising whistle. **bubble_pop**: a glass bauble
shattering. **roll_tell**: a long glass creak, like a pane bending. **dive_tell**: a deep glass gong over a chain
rattle. **dive**: a long, sinking slosh. **shrug**: a glass fin's whip-crack. **set**: cooling glass crackle, for rafts
and the shelves. **shatter**: a big glass smash. **tail_tell**: a low chain rattle. **lunge_tell**: crackling like fat
in a pan. **breath_tell**: a bellows inhale. **breath**: a furnace roar. **forge_bell**: an anchor bell, slow.
**chain_snap**: a heavy iron crack. **boil**: a rising roar for the phase 2 transition. **gate_ram_tell**: an iron
grate grinding. **gate_ram**: iron grate struck, a basin-wide thud. **final_set**: a long crackle like a lake freezing.
**death**: the head's glass splitting, then quiet. `exile_frontier:entity.slagback.clack`: claws clacking.

## Build plan

**Classes** (Exile Frontier, `boss/wyrm/`, each under 600 lines):
- `CrucibleWyrmEntity`: the host (head). Synced `PHASE`, `STATE`, `RIDE`, `BEADS`, `HOLDS`; boss bar; phase scripts;
  damage gating (in the glass immune, airborne 20%, above the glass full). The attack list lives in `WyrmAttacks`
  (data: tell ticks, event id, sound, shape, damage share), so the entity stays small.
- `WyrmSegmentPart` (`PartEntity<CrucibleWyrmEntity>`): one per bead and tail piece; forwards hurt to the host with
  its bead index; its AABB swaps size when spent; its top face is a `RideSurface`.
- `CrucibleWyrmRenderer`, `CrucibleWyrmHeadModel`, `CrucibleWyrmBeadModel`, `CrucibleWyrmTailModel`,
  `CrucibleWyrmAnimations` (with the art branch's `Keys`), glow layer.
- `WyrmRide`: the ride's lap path past footing, the crest timer, the dive-tell placement rule (only alongside footing,
  never a ringing deck) and the catch.
- `ShellRaftBlock` (set glass with three crack stages and a timer), `AwashDeckBlock`, `CrucibleArena` (the basin's
  layout as data: deck centres, catwalks, Strand, gate, sink order, the last ride's path).
- The summon's rod and lure belong to the Kiln's fishing (#434); the fight itself uses no rod or line.
- Data: `data/exile_frontier/boss/crucible_wyrm.json` (health shares, timings, ride lengths), loot table, sounds.json,
  lang, bestiary entry `bestiary/crucible_wyrm.json`.

**Reused.** `Resonance` (dissonant, hollow, bossFell), the Slag Regent's leash-and-cool pattern and its
`BossShot` kit for its own spit (`wyrm_glass_glob`: a gather of white-hot glass drawing a thread behind it, not the
Regent's `MoltenGlobProjectile`; #2065), the Foundry Keeper's entity-event animation start, `FoundryData` flags
(`boss/crucible_wyrm`), Exile Core's `Heat` and climate for radiant heat, Exile Core limbs for glass burns, Adrenaline.

**Shared boss primitives** (these should live outside this class):
- `Telegraph`: a tell with ticks, entity event, sound and floor shape, landing on a callback, with a per-phase cap on
  live tells and the 20-tick grace window after a knockdown.
- `BossArena`: leash and heal, placed-block rule, unbreakable volume, heat-column ceiling, Hollow seal.
- `BossPhases`: synced phase, health thresholds, scripted transitions with no-attack windows.
- `BossParts`: a multipart host with `PartEntity` hitboxes that match drawn boxes.
- `SegmentChain` (new): follow-the-leader positions at a fixed pitch from a path history, with tangents for rendering;
  reusable by the Wyrm core construct and any serpent.
- `RideSurface` (new): carries a player standing on a moving part's top face by that part's motion each tick, with a
  crouch-to-hold check against a roll and a shrug-off that lands the player on the nearest footing. Kept in this boss
  until a second consumer (a walkable boss or mount) arrives.
- `AwashSpread` (new): a timed front of block replacements from an edge inward (sinking decks, the shrinking Strand),
  warned by a bell before it starts.
- `GlowLayer`, and `KnockbackRule` (knockback that never points toward a hazard volume; it also picks the catch's
  landing spot).

**GameTests.** A player standing on a bead's top moves with it for a whole lap; a riderless Wyrm dives and keeps its
back under; a crouching rider holds through a roll and a standing one lands on footing for 10%; a rider aboard at the
dive lands on the nearest footing, never in the glass and never on a ringing deck; the dive tell only starts alongside
footing; a bead in the glass takes no damage and one above it takes full; a bead shatters at 5% and its cracks survive
a dive; phase thresholds at 65%, 30% and 10%; each forge's bell rings 200 ticks before its first awash ring; no breach
targets a ringing deck; every knockback vector points away from the glass; the last ride's shelves run unbroken from the
Strand to the gate; placed blocks melt in 40 ticks on glass; the leash heals after 200 ticks away; each part's AABB
equals its drawn box; the Hollow counter switches to lunges after 30 s on the Strand.

**Bestiary page.** Name and sketch (a coiled bead serpent), habitat (the Crucible, the Kiln), level 92, drops, then
"weak: only above the glass, and it only shows its back to throw off a rider", then the Ledger margin line.

**Built, slice 2 part 1 (#3145, not compiled).** Its later blows that need nothing of the sinking forges
(`WyrmLateBlows`): the Blown Bubble (`WyrmBubble`, popped by any hit; one in phase 2, two in phase 3), the Kiln Breath
(a 60° cone 14 long for 40 ticks, shaded by anything solid between the mouth and you) and the Beach Lunge (a lane 12
long, then 60 ticks beached). Phase 2 mixes the bubble into phase one's three; phase 3 is lunge, breath, bubbles and
lash.

**Built, slice 2 part 2 (#3145, not compiled).** The rest of the fight but its last ride:

- **The ride** (`WyrmRide`). A breach's landing, a coil and a beach lunge light its lugs (40 ticks, the coil's whole
  length, 60 beached); it lies still while they glow, and whoever comes within 2.2 blocks of its back is aboard. Ridden
  it swims its lap for 160, 120 or 100 ticks by phase (200 out of a coil). Its back is solid underfoot (its hitboxes
  collide while boardable or ridden, `WalkableBody`) and carries whoever stands on it (each client moves its own
  player with the stretch of back under them). The crest's four stages are synced; the Roll comes every 80 ticks (20
  tell; crouch to hold on); the dive tell starts only alongside footing (it swims on up to 80 ticks to find some); the
  catch sets a thrown rider on the nearest sound deck, raft or stretch of the Strand for 10% and the grace window.
  Mid-ride it only spits, and never at a lone rider.
- **The beads trail the head** (`SpinePath`, shared with the Sapper Leviathan): the hitboxes by the rig's solver, the
  bones by the model on top of the clips. The tail lash strikes from where the tail really is.
- **The damage gate.** In the glass it takes nothing (a spark and a hiss; the spit's flinch still counts the hit); in
  the air of a breach or a lunge a fifth; ridden, boardable or beached all of it.
- **The basin** (`WyrmBasin`), laid about its centre when the fight starts and taken up when it ends: four 9 × 9
  forge decks at radius 20 (W, NW, NE, E), each round a 3 × 3 forge; in phase 2 the NW bell rings 600 ticks in and the E
  bell 1,800 ticks in, the other two at phase 3; a bell rings 200 ticks, then the glass takes a ring of the deck every
  60. From phase 2 a shattered bead throws its shell down as a 3 × 3 raft for 900 ticks; at phase 3 the rafts stand up
  on the Strand as slabs. Phase 3 opens with 500 ticks of bubbles only.
- **Twin Breach** (phase 2): a second ring and lane on another player at least 8 blocks off, 20 ticks later; a third
  from six players. Only the first is the head's and opens a boarding window. No breach lands within 8 blocks of a
  ringing deck.
- **The Coil** (`WyrmCoil`, phase 2) and **the Wake slop** (`WyrmWake`, every phase), as the tables have them; a slop
  never starts while it is coiled, boardable or ridden.
- **Slagback crabs** (`WyrmCrabs`): a pair after each boarding from phase 2, one a player at most; they crawl to the
  nearest unspent bead, clack 20 ticks and clamp it shut; washed off when it goes under.
- Sounds: every `entity.crucible_wyrm.*` event the fight plays has a vanilla stand-in in `sounds.json`.
- GameTests: `CrucibleWyrmGameTest` (ride lengths and crest, the catch's footing, the decks' places, the coil, slop,
  lanes and crab cap, the beads' places).

**Built, the leftovers (#3453, not compiled).**

- **Catwalks** (`WyrmBasin.catwalk`): five plank spans hung with the decks, one between each pair of neighbours and
  one from each end deck out to the Strand, on the decks' ring (outside the lap). A span drops when a deck it hangs
  from goes under.
- **A Twin Breach is a body**: the second and third lanes are queued with their tells, and the Wyrm leaps each in turn
  (`WyrmAttacks.twinLanes`); the boarding window opens after the last.
- **The last ride at 10%** (`WyrmLastRide`, `WyrmRide.openLast`): it lunges onto the Strand and lies boardable for 60
  ticks, then runs for the sea gate (about 216 ticks at this basin's size) with rolls every 50 ticks, paired 10 ticks
  apart in Dissonant, and no crabs. A rider who stays on to the gate rams it shut on the Wyrm's head (the head takes
  the blow; through the run only the head can be hurt). Missed, it turns for home and tries again after 600 ticks.
  Glass shelves set beside its path as it runs and hold 400 ticks. On its death the body sets as a monument of tinted
  glass that crumbles over 6,000 ticks (`WyrmMonument`, kept by the level so it outlives the Wyrm).
- **Dissonant** (`WyrmModes`): from 25% the tide comes in, one row of the Strand every 1,200 ticks to six rows, with
  a bell 200 ticks before each; the shallows burn anyone not in Pyrrhium boots. In phase three it rains cullet every
  400 ticks: twelve marked shards after a 40-tick tell.
- **Hollow** (`WyrmModes`): anyone who stands on the Strand for 60 seconds running is beached on: the next breach
  comes up under them there.
- Sounds: the new events have vanilla stand-ins in `sounds.json`.
- GameTests: the catwalks' places against the lap, the last ride's length and shelves, the tide, the watch and the
  twin lanes.

Also fixed: a roll that threw the last rider no longer leaves the Wyrm waiting on a dive that never comes
(`WyrmRide.tick`).

**Built, the last leftovers (#3459, not compiled).**

- **The Starfire lure and the Casting Stone** (`StarfireLureItem`, `CastingStoneBlock`, `WyrmRegistry`). The lure is
  two Pyrrhium dust and a glass block (kiln glass and the Pyrrhium hook are not items yet). Use it on the Casting
  Stone and the stone's rod casts it 27 blocks out the way the stone faces: the Wyrm rises where it lands, looking at
  the pier, with the basin centred there, so the stone stands on the Strand's edge. One lure is spent a call, and a
  repeat kill drops the next (`lure_repeat`). The stone is at the end of a basalt pier three wide, run south from the
  Glassmelt hall's rim (`ReachHalls.buildCastingPier`), so a cast lands on the hall's hearth; an older world gets the
  pier on its next visit. `/exile boss crucible_wyrm` still calls it ahead of the caller.
- **The Gaff** (`exile_tinkers:gaff`, `GaffModifier`), Dissonant's drop: on a melee weapon, a hit on a foe that is
  moving away pulls it about a block and a half back toward you, once every 40 ticks a foe; knockback resistance
  scales it. The loot table pays its crystal on the first Dissonant kill and one time in five after
  (`boss/crucible_wyrm/dissonant`).

Known gap: the Glassblower's seat is ten blocks north of the hearth, inside the basin a cast centres there; the seat
wants moving out past the Strand when the basin is built as a place. Art owed: the lure's and the stone's own
sheets (vanilla stand-ins), the Gaff's icon, the wake's glow on the glass, the slagback's own body, the lugs' glow overlay, the shelf's and the catwalk's own blocks
(black glass and dark oak planks stand in), and the real sounds.

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Riders: stand on its back on a RideSurface (crouch to hold through a roll).
- Monument: the set body crumbles after 6,000 ticks, so a refought Wyrm is no kiln-glass quarry (rule 5, finite early).
- The Annealer keeps snapping its tails.

The questions as the planning pass left them:

1. **How riders hold on.** Stand on its back with `RideSurface` (free running along the beads, crouch to hold through a
   roll; simplest to read, harder to build on a moving multipart), or vanilla passenger seats on each bead (no slipping
   and cheap to build, but riders hop seat to seat and rolls become a scripted dismount)?
2. **The monument.** Leave the Wyrm's set body and its shelves in the basin as about 360 kiln glass blocks (a causeway
   into the sea, and kiln glass for whoever mines it), or crumble them after 6000 ticks so the arena resets cleanly for
   repeat fights?
3. **The Annealer's verb.** Keep snapping its tails (no collision, glass's own physics), or keep the idea list's quench
   and instead move the Foundry Keeper or the Slag Regent off water?
