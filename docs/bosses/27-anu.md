# Anu, Exhumed Pharaoh

**Rung / act / level band:** Act 5 side boss, beside the Slag Regent and the Gale Orrery (not a ladder gate, so he
stays off the Reckoning Board). Levels 36 to 45, fought at level 42. **Fight:** 3 to 4 minutes, 3 phases (Dissonant
adds a fourth). **Status:** new (2026-12-07). Ian: Anu "becomes a pack boss" (#2493). He comes from Fossils and
Archaeology: Legacy (`fossilslegacy:anu`), whose fight is replaced whole. Only the name and the idea of a piglin god
are kept.
**Signature verb:** tip his scales. Anu carries a balance beam across his shoulders with his own heart in one pan and
a feather in the other. Every blow lands on one side of him, and the beam leans toward the side that took more. Put
enough on his heart's side and the pan hits the floor and spills the heart, his one real wound.

**Lever (a condition, #1130):** the beam leans by the damage taken on each side of his body (left or right of his
facing, by which part was hit) over the last 6 seconds. At full lean (one side has taken 60% more than the other, and
at least 4% of his health) that pan grounds. Anything that deals damage counts, whatever the source: blades, arrows,
spells, a charge, a servant, a tamed revived animal. It never asks who struck. **A revived T. rex biting his left
flank tips him just as a sword does**, which is the fossil chain's payoff in the fight.

## Who he is

Before the Nether burned, the piglins had kings who were gods, and the last of them was Anu. His priests embalmed him
in a soul-sand valley among the great bones, and weighed his heart against a feather, as the rite asked. The heart was
heavier. So they sealed him in, scales and all, and let the valley's ash fossilize everything around him. The heart
kept, under linen and resin, for an age, until someone with a culture vat learned that anything kept can be brought
back. Ledger margin: "He was found wanting once. Help the scales along."

## Summon and arena

- **Where.** **The Weighing Hall**, a sunken pyramid in a Soul Sand Valley, among vanilla Nether fossils. It is placed
  by the pack's structure pipeline ([structures-from-models.md](../structures-from-models.md)), one per Nether region,
  marked on the Ledger's map once the player has a Canopic Heart.
- **The call.** The **Canopic Heart**: a mummified heart fragment, found in the hall's outer tomb, is analysed for
  DNA and cultured at the culture vat (the fossil chain, Act 3 to 5, [fossils-intake.md](../plans/fossils-intake.md)).
  The cultured heart is set in the left pan of the great scales on the hall's altar. The pan sinks, the floor seal
  cracks, and Anu rises out of the floor over 100 ticks, bandages first. A summoner takes its own act's materials.
- **The hall.** 44 by 44 blocks, soul soil floor, 14 high. Six fossil pillars (great ribs, 3x3, to the ceiling) are
  the only cover. The forty-two Assessors (statues) line the walls; they watch and do not fight. Soul-fire braziers
  give the light.
  **Built (#3099, not compiled):** `tools/structures/weighing_hall.py` writes the hall as the jigsaw structure
  `exile_frontier:weighing_hall` (Soul Sand Valleys, one to a 48-chunk grid, floor at y 38), and `AnuHall` mirrors its
  plan. The altar (`WeighingAltarBlock`) holds the great scales: a Canopic Heart set in its pan sinks the pan, cracks
  the floor seal and raises him there. The Assessors (`AssessorBlock`) stand on plinths along the west, north and
  east walls; the Last Weighing lights their eyes in turn from the door round to the door. The outer tomb past the
  south door holds the sarcophagus with the heart fragment, four canopic jars and the stair up to the valley. Blocks
  are vanilla blackstone, bone and soul soil; the altar and the Assessors are cuboid stand-in models. Still owed: the
  culture-vat recipe from the fragment to the heart (it needs Legacy's jar to write against), the Ledger map mark, and
  the Assessors' eyes following whoever comes in.
- **Arena rule and anti-cheese.**
  - *Leash:* he never leaves the hall; dragged out, he sinks into the floor and rises at the altar, healing 1% a second
    (the shared rule).
  - *Height:* he floats, and rises to 10 blocks to follow a player on a tower; a tower over 4 blocks is struck by Sun
    Bolt until it falls (placed blocks only).
    **Built (#3099, `AnuHeight`; not compiled):** he rises to stand level with a target more than 1.5 blocks over the
    floor, up to 10, and drifts toward them while aloft; every 50 ticks a Sun Bolt with its usual tell breaks the block
    under a player standing over 4 up. In the hall "placed" is a fight block (below); away from one (an egg, the
    operators' call) it reads as anything but soul sand, soul soil, bone block and what a wither can't break.
  - *Placed blocks* are fight blocks (`FightBlocks`): they crumble to soul sand 400 ticks after placement. The pillars
    and floor are protected.
    **Built (#3099, `AnuGuard`; not compiled):** a block a player sets in the fight crumbles away in a spill of soul
    sand 400 ticks on, and all of them go when the fight ends; nothing of the hall's own breaks, by hand or by blast,
    while he fights.
  - *Creativity is allowed:* revived animals, servants, turrets and siege engines all tip the beam (the lever).
- **Reset.** No player in the hall for 300 ticks: he sinks, heals to full, and the Canopic Heart returns to the altar
  pan (it is not spent on a reset, only on a kill). Built: the altar's pan shows the heart at rest, and a bare hand
  on the altar presses it down again.
- **Hollow** seals the hall's door with a linen curtain that lets nothing out. Built: a player who steps into the
  doorway is turned back in (`AnuGuard`); the curtain itself is drawn in his feather down until it has a model.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** The soul soil floor and the pillars are
protected, and placed blocks crumble (the rule above). **At rest**, before he sinks, he stands at the altar weighing:
the great scales' pans swing and settle, and the Assessors' eyes follow whoever comes in. **In the fight** sand blows
from his wrappings where he walks.

## Model

**Silhouette in one line:** a gaunt piglin god seven blocks tall, wrapped in tar-black linen under a beaten-gold tusked
mask with a sun disc, floating, a great balance beam across his shoulders like a yoke, two gold pans hanging on chains
to his knees: a glowing heart in the left pan, a white feather in the right.

- **Size:** 7 blocks to the crown of the disc; the beam is 6 blocks wide. GeckoLib 4.9.5 (README § Building a boss's
  look), rigged with `geo_rig.py`.
- **Part tree:** `root` > `body` (narrow ribcage under linen) > `beam` (the yoke, on a pivot at the neck) > `chain_l`,
  `chain_r` > `pan_l` (with `heart`), `pan_r` (with `feather`). `neck` > `head` > `mask` (with `disc`, `tusk_l`,
  `tusk_r`). `arm_l`, `arm_r` (two bones each, long-fingered). Below the waist the legs are bound into one tapering
  `shroud` that trails linen.
- **Texture:** one 1024² sheet. Palette ramps: `tar_linen` (umber to black, frayed), `beaten_gold` (warm gold, hammer
  marks), `mummy_hide` (grey-green), `soul_glow` (cyan, for the eyes and the heart's light).
- **Glow layer:** the heart (it beats faster as he weakens), the eyes, the sun disc before a Sun Bolt.
- **Parts:** Monster Expansion parts on the bones (`PartedBoss`). The `beam` is a clang part (×0, never breaks). Each
  `pan` is a part with health whose chains wear; the `mask` takes ×0.3 and cracks off in phase 2, showing the
  mummified piglin face (×1.0). `tusk_l` and `tusk_r` break (a broken tusk ends Gore on that side). Arms are organic:
  linen tears and shows bone, then they wound. In phase 3 the **left arm breaks to a stump**, which ends the Ankh Sweep
  on that side (Limbs). The `heart` is a ×2.5 hitzone, but only once spilled (below); in its pan it cannot be hit.
- **Damage reads from afar:** torn linen strips trail him, the beam's lean is visible across the hall, and the heart's
  light grows with every spill.

## Animations

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| `rise` | summon scene | 100 | bandages rise out of the floor, then the beam, then he straightens and the pans swing |
| `idle` | loop | 60 | floats, the beam rocking slowly, the shroud trailing |
| `ground` | event 80 | 30 | the heavy pan slams to the floor, he buckles toward it |
| `spill` | event 81 | 20 | the heart rolls out of the pan onto the floor, still tethered by a resin thread |
| `regather` | event 82 | 40 | he scoops the heart back and rights the beam |
| `bolt_windup` | event 83 | 20 | the sun disc brightens, head tilts back |
| `gore` | event 84 | 18 | a low tusk lunge |
| `sweep_l`, `sweep_r` | events 85, 89 | 36 | an ankh-shaped sweep of one arm, the body wheeling through it |
| `stagger` | event 94 | 24 | a part struck off him: head thrown back, arms flung wide, then he gathers himself |
| `swap` | event 86 | 30 | (Hollow) lifts the beam over his head and turns it round |
| `death` | event 87 | 120 | the beam settles level, the heart dims, he sinks back into the floor wrapped |
| `call` | event 95 | 24 to the land | Call the Embalmed: both hands sweep low and out to the walls, then lift, palms up, drawing them out of the floor |
| `revive` | event 96 | 24 to the land | Bone Revival: his right hand reaches for a pillar, closes, and hauls the fossil up out of it |

The beam's lean is no clip: `AnuGeoModel` turns the beam each frame from the synced tilt, and the pans hang plumb
under it.

Bespoke particles: `anu:sun_bolt` (his own projectile, a gold sliver trailing cyan), `anu:feather_down`,
`anu:soul_ash`, `anu:resin_thread`. No vanilla stand-ins.

## Attacks

Damage is a share of an on-band player's health; every tell holds at least the Act 5 minimum. **The tension that runs
through the fight:** the verb asks the group to crowd his heart side, and his attacks punish crowding.

### Phase 1, the Weighing (100 to 65%)

- **Sun Bolt:** a gold bolt at a player, 20-tick tell (disc glow), 12%. It **chains** to the nearest other player
  within 4 blocks, then again, so a clump takes it three times. Spread along his heart side.
- **Gore:** a tusk lunge along a 2-wide lane, 16-tick tell, 18%, knockback.
- **Ash of Ages:** rings of soul ash rise from the floor in sequence from him outward, 24-tick tell per ring; jump or
  stand in a gap.
- **Call the Embalmed:** two embalmed piglins (*Necrosus porcinus*) climb out of the floor at the walls. They die fast,
  and their hits on his body count for nothing.
- **He turns.** He turns to face the player who last hit his heart side, which swings that side away. The group works
  round him.
- **Grounded:** his heart pan touches down and he is stunned 60 ticks at ×1.5. The heart spills for 100 ticks (×2.5),
  then he regathers. If the feather pan grounds instead, he is stunned 40 ticks with no spill.

### Phase 2, Judgement (65 to 30%)

The mask cracks off. The lean now needs 50% more instead of 60%.
- **Ankh Sweep:** a 180° arc on one arm's side, 22-tick tell, 22%. Duck behind a pillar or step past the arm.
- **Weigh the Living:** he marks one player with a feather over their head. For 6 seconds their hits count double on
  the beam, **for whichever side they hit**. A player who strikes the feather side by mistake undoes the group.
- **Bone Revival:** he raises a fossil from a pillar into a skeletal raptor for 20 seconds. It hunts the player
  furthest from the group; break it and it crumbles. He revives what's dead, as you do.

### Phase 3, Found Wanting (30 to 0%)

The heart beats visibly and its glow lights the hall.
- The left arm breaks to a stump (if it hasn't already): Ankh Sweep only on the right.
- **The Last Weighing** (set piece, once, at 15%): he rises 6 blocks, the beam levels, and the Assessors' eyes light
  in turn round the walls for 10 seconds. The group has those 10 seconds to tip him heart-down by a full lean. If they
  do, the heart falls the whole way, he follows it to the floor, and the window is 160 ticks at ×2.5 (usually the
  kill). If they don't, the heart pan rises out of reach and he heals 10% of his health, once. The Assessors' count is
  the tell: no hidden timer.

### Dissonant (fourth phase)

**Swapped Weights:** after each grounding the heart moves to the other pan (the `swap` clip, 30 ticks), and the feather
side weighs double toward the lean. The group must read which pan holds the heart every time.

**Hollow counter:** if the heart grounds twice in one phase, he swaps the pans (as above) for the rest of that phase.
The swap is shown, never silent.

## Fairness

- Every attack has a tell with a tick count; the largest single hit is 22% (the Ankh Sweep).
- A grounding stun gives everyone a window, including the far players.
- **The hardest combination** is Weigh the Living on a player inside a Sun Bolt chain while the beam is near full lean.
  The way out: the marked player stops hitting, steps out of the chain, and the group finishes the lean.
- He never strikes from behind the beam: his back is a dead angle, which is where a solo player can rest a beat.
- **Solo:** a solo player tips the beam alone. The 6-second window and his turn toward the last hitter are tuned so a
  player circling his heart side can ground it about every 40 seconds.

## Health and scaling

Solo base matched to the Slag Regent's figure in trials (`/exile trial`, [trials.md](trials.md)), scaled for the
group by `Scaling.partyHealthFactor` (README § Boss health). The lean thresholds are fractions of what each side took,
so they hold for any group size.

## Drops

- **Feathergold**, his material (below), as a few ingots: the boss's lesson as a trait.
- **Anu's mask**, a trophy and wall decor.
- **The Canopic Heart, stilled**, for the bestiary page and the Recurrence. Built (#3099):
  `exile_frontier:stilled_canopic_heart`, one a fighter on the first kill and one on each repeat
  (`loot_table/entities/anu.json`).
- His bestiary page (kind `boss`, scholarly voice), and a boss share row in `exile/boss_shares/`.
- No gear drops (the pack's drop rules).

### Feathergold: his material

**Role: Weighing.** Hits landed on the same side of a foe (its left or right) build a stack. The fifth hit on that
side throws the foe off balance: it staggers for 1 second, and that hit strikes half again as hard. A hit on the other
side clears the stack. A Tinkers head material, Act 5.
- Not Enderite's Displace (the lunge ends behind the target), Moonhorn's Unmoored (anything airborne), Heavyweight's
  Wrecking (a shove into a wall) or hepatizon's Recurrent (armour).
- Gold keeps gilding. Feathergold is gold beaten feather-thin over the heart pan's resin, a boss alloy as cinderite is.
- Its row goes in [material-roles.md](../progression/material-roles.md) with the build issue.

## Checked against the ladder

- **Verb:** no other boss is beaten by where on its body you hit. The Matriarch's pegs choose her lanes, the Crane
  Foreman's booms are made to cross, Kaplan's floor is cut and the Selenarch is pushed. Tipping a beam by the side
  struck is new. It works no arena device (the five stay five): the beam is his body.
- **Weigh the Living** marks a player as a multiplier, not as the boss's attention. It is not the Warden's noise or
  the Wither's brand, and it is not passed.
- **Bone Revival** raises an add, as Call the Embalmed does. Neither is a swallow or a grab, so the Consort and Kaplan
  stay alone there.
- **Epithet:** *Exhumed Pharaoh*. A named person takes a title. No word repeats on the roster.

## Build

Build issue: [#2533](https://github.com/cybersicilian/exilecraft/issues/2533) (slice 3 of [fossils-intake.md](../plans/fossils-intake.md) § 5). It covers the hall, the Canopic Heart
chain, the rig and the fight. It is planning only until Ian schedules it.
