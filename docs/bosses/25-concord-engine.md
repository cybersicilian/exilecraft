# The Concord Engine

**Rung / act / level band:** rung 9 *side*, the Act 9 capstone: open once the Siege Loom, the Cannon Walker and the
Drill Abbot have each fallen in the world; monster level 88 (band 85 to 90). **Fight:** 6 minutes target (5 to 8), 3
phases. **Status:** new (Ian, 2026-12-03: "the three mechanical bosses should be able to combine in a separate boss
fight into one boss"); model and clips built (`concord_engine`, below), fight not built.
**Bar:** *The Concord Engine*, epithet **Threefold Colossus** ([epithets.md](epithets.md)).
**Signature verb:** uncouple it. Three couplings lock the order's three engines into one, and each coupling is worked
loose only by its own engine's verb: stall the drill in a trench (the Abbot's collar), drop the kingpin from inside
the dead zone (the Walker's), or plug a whole card so the jacquard misreads and throws its clamps (the Loom's). Which
coupling the group springs, and in what order, decides what is left of it.
**Lever (a condition, #1130):** a coupling springs when its engine's own condition is met: open space across the
Lance's line (the Abbot's), the kingpin's pool emptied by hits from under the keel (the Walker's), every hole of one
card filled before the read (the Loom's). Each is already a lever with several roads in its own plan; the Concord adds
that the three levers stand in three places (in front of it, under it, behind it), so a group splits its work.

Siblings: the three engines it is made of. Their verbs are kept, not repeated: each is a road to this boss's verb,
and none of them ends the fight alone. Nobody else on the ladder is taken apart, and nobody else puts itself back
together in front of you.

## Who it is

The order built the three engines to be one. The Long Siege's last wall was too high to weave, too thick to shell and
too deep to undermine, so the proving corps, the delving house and the siege weavers drew a coupling: the Walker
carries, the Abbot works, the Loom reads the pattern for both, and the order called the joined engine the Concord.
It took the wall in a night and was never coupled again; the three were parted and sent to their own hangars. The
Second Starfall woke all three, and each kept the coupling order on its last card. Bring them their couplings and
they will keep it. Ledger margin, in three hands: "It carries." "It works." "It reads." Under them: "Take it apart."

## Summon and arena

**Where.** The **Muster Yard**, one per world, on the nearest valid ground to the middle of the three hangars (the
Loom's under the Stonewood Barrens, the Walker's at the Erg's edge, the Abbot's under the Tusk Steppe), so the yard
sits on real geography between them and the three hangar roads meet in it (`docs/lore-generation.md`: every event
leaves a site; the Concord's night is in the Founding Record). The yard is sealed by a Cast Lock keyed to all three
hangars: it opens when the last of the three engines falls.

**How it is called.** Each engine drops its **coupling** on every kill: the Loom its **clamp**, the Walker its
**kingpin**, the Abbot its **collar**. All three set into the **muster dais** at the yard's head, with 6 Resonant motes,
call it. The three cradles round the yard open together, and the three engines wake in them (each with its own summon
clip, untargetable), then converge on the coupling cradle in the middle and couple (the Concord's `couple` clip, 160
ticks, untargetable, no damage). Repeat summons take one new set of couplings.

**Shape.** A round sunken yard 64 blocks across, floor 12 below grade, walls of range stone (Foundry-stone rules). The
floor is three sectors, each its engine's own ground, so each road has its place:

| Sector | Floor | Built for |
| --- | --- | --- |
| The spoil third | Spoil 3 deep over plate, diggable (the Abbot's deck rules) | Trenches across the Lance's line |
| The range third | Sand over range stone, two traverses (7 x 3 x 2) and one roofed bunker | Cover from the brackets |
| The loom third | Warp grooves in range stone under the gantry | The card's fences |

The **coupling cradle** in the middle is a raised ring 9 across. The **gantry**, the Loom's own 25-block beam on two
piers, spans the yard through the cradle: in the Concord's phases the Loom is the gantry (its entity stays, its
trolley and jacquard on the Concord's back); in the Muster phase its trolley runs the beam again.

**Arena rule and anti-cheese.** The Walker's leash, reset-heal and snapshot (the yard restores trenches, craters, cover
and fences over 200 ticks); the Abbot's deck rules (only the spoil third is diggable; placed blocks in the spoil are
loose); the Loom's card rules (a card checks its holes, not who filled them). Anyone above the rim for 40 ticks gets
an airburst at their height with the normal tell. Hollow seals the yard.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: heavy.** Its brackets crater the yard and its body
tramples placed blocks. The traverses, the bunker, the gantry and its piers, the cradle and any dug trench are spared,
so every coupling's road stays open; the yard restores in 200 ticks (the rule above). **At rest** the three engines
idle in their cradles, pistons ticking. **In the fight** its couplings vent steam as they strain, a puff at each, no
damage, never hiding a coupling.

## Model

**Silhouette:** a 12-block colossus: the Walker's four heron legs and gun deck for hips, the hooded Abbot riding the
deck as its body with the drill as its right arm and the censer held up in its left hand, the Loom's jacquard standing
behind it like an organ loft on a two-strut mast with the card loop drum on top, the punched card hanging down its back
between the chute rails, and the Loom's two shuttle boxes as sponsons on the hull's flanks, mouths outward.

**Built from the three models, not redrawn** (`tools/textures/boss_drafts/concord_engine_rig.py`): the rig loads the
three engines' own rigs and places their bones under three group bones, prefixed by engine, so every part keeps its
look, skin and clips:

```
root
├ w_*   the Cannon Walker whole (hull, turret, cradle, barrel, legs), less its mortar wells, mantlet and bolts.
│       Coupled, its turret is sunk 26 px into its race (SINK; the Abbot rides over it) and the barrel is its hip
│       gun. w_kingpin (with w_kingpin_glow) hangs 1.5 blocks under the keel.
├ abbot (on w_hull) → a_*  the Drill Abbot whole, less its hopper and spoil: its chassis set on the deck 100 px up
│       (SEAT), treads straddling the sunk turret, drill forward over the barrel. a_collar (with a_collar_glow): its
│       clamps grip the deck's edges. heart: the coupling ring under the Abbot's hull, between its treads.
├ l_mast (on w_hull) → l_*  the Siege Loom's jacquard (head, panel and lamps, card drum and loop, reader and needles,
│       chute, card with its holes and plugs) on two struts from the deck's rear, so the card hangs behind the rear
│       feet 1.5 blocks up. l_clamp_l / l_clamp_r (with _glow): its clamps reach forward onto the Abbot's mantle.
├ l_sponson_l / _r (on w_hull, with _lid): the Loom's shuttle boxes on the hull's flanks between the hips, each the
│       other side's box so its mouth faces out; their pickers are left behind (they would stand in the hull).
└ l_hoist_0..3 (on root): the gantry's hoist chains, hooked on the Abbot's mantle at rest; shown only in couple and
        split, where they carry the Abbot on and off and the jacquard down and up.
```

The rig composes with `geo_rig.subtree` and `graft` (copies under a prefix, moved, hung from a new parent), so a key
written for an engine plays on its copy under the prefixed name (`renamed`). Size: 12.3 blocks to the card drum,
10.3 sponson to sponson (8 foot to foot), 11.9 nose to tail with the barrel; keel 4.6 blocks up as the Walker's, so
the dead zone under it is the Walker's. Skin: the three engines' own materials tables under their prefixes (enamel,
chrome, void violet, engine bronze); the couplings chrome and engine bronze with Resonance glows.

**Parts (hitboxes):** the Walker's legs and deck and the Abbot's drill as in their plans; the **heart** (the
coupling ring under the Abbot's hull, where the three couplings meet: 1.5 x 1 x 1.5, 100%, x2 while it kneels after a
coupling springs); w_kingpin (1 x 1.5 x 1, takes hits only from inside the dead zone); the card (the Loom's).

**GeoModel duties (game side):** aim (the Walker's turret yaw and cradle elevation, the Abbot's lantern), the card's
holes and plugs by synced state (as the Loom's model), a coupling's glow off while it is sprung or cold (the clips
key it too), the hoist chains shown only in `couple` and `split`, the Abbot's cleats slid by distance and its flutes
lit while the bit spins (as the Abbot's). The clips already keep the card off the floor: it rides up its chute as the
Walker kneels, so it hangs at the same height, in reach.

## Animations

Every clip is choreographed in `concord_engine_moves.py`, most of it the three engines' own moves renamed under their
prefixes (the Walker's leg solver plants its feet; the Abbot's arm keeps its hand on the drill; the censer's chain
hangs), so the parts move as they do apart. The Abbot is set by world targets (`seat`), so it rests on the floor
whatever the Walker's hull does; the censer is carried 45 degrees up, clear of the front-left thigh.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | always | 80 loop | The Walker breathes on its legs, the Abbot's lantern sweeps, the card drum ticks, the sponson lids rattle |
| walk | movement | 40 per stride | The Walker's diagonal gait under a rocking Abbot; the jacquard sways on its mast, the card swings |
| couple | summon | 160 | The Walker kneels in the cradle and runs its gun in, the hoists lift the Abbot from the floor ahead onto the deck, the turret sinks, the collar closes and the kingpin drives down, the hoists lower the jacquard onto its mast, the clamps shut, it rises and the couplings, the heart and the lamps light together |
| lance | event | 30 tell + 15 + 15 | The bit spins up, the gun runs in, the Walker sinks and noses down 24 degrees; the drill swings down and bites the floor between the front feet; then back up |
| stall | event | 10 + held | The lance stalls in its trench; the collar springs, the Abbot slews 12 degrees on the deck, its gearbox swings open |
| relock_collar | event | 40 | The drill tears free, the Abbot slews square, the collar clanks home, it stands |
| kingpin_drop | event | 20 + held | The kingpin drops out of the keel and topples out from under it; the deck slumps left, it kneels |
| relock_kingpin | event | 40 | The kingpin is winched upright in six pulls and rams home, the deck rights, it stands |
| misread | event | 30 + held | The jacquard reads a full card, its needles jam and its drum shudders, it throws both clamps and tips back; it kneels |
| relock_clamps | event | 40 | The jacquard rights itself, the clamps clank shut, its lamps come back, it stands |
| bracket | event | 23 | The hip gun fires (the Walker's `fire`), the whole Engine rocking on its legs |
| shuttle_l / shuttle_r | event | 32 (24 tell) | One sponson's lid bangs open, smoke at its mouth; it throws, kicking back on its bracket |
| censer_raise, censer_sweep | event (phase 3) | 25, 40 | The Abbot's own: the arm lifts from its carry, the chain whirls out |
| split | 60% | 100 | The couplings blow in steam and go dark, the hoists draw the jacquard up to the gantry, the Walker kneels and the Abbot rolls off the nose to the floor, the turret rises, the Walker stands alone |
| death | event | 100, held | The collar, clamps and kingpin spring one by one, the card drops off its chute and falls flat, the mast topples back with the jacquard, the Abbot tips over on the deck, the Walker's legs give way |

The Muster phase uses the three engines' own entities and clips.

## Attacks

Damage is a share of an on-band player's maximum health with on-band armour, before limb spread. **No single hit
exceeds 50%.** A fairness director (the README's shared primitive) keeps 40 ticks between any two tells, and never
lets two of the three thirds wind up at once.

### Phase 1: the Concord (100% to 60%)

It walks the yard at 1.0 block a second and keeps its deck over the cradle's half of the yard. The dead zone under its
keel is the Walker's (the hip gun never targets within 10 blocks, the shuttles never under the deck).

| Attack | Tell (ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Lance** (the Abbot) | The lantern marks a player and one chant note sounds; the drill spins up, the gun runs in, the deck sinks nose-down, and a rust-red dust stripe 3 wide runs from its forefeet to the wall along the player's line (30) | The drill bites the floor between the front feet and the plume runs the stripe at 1 block a tick | Be 2.5 blocks off the stripe. A trench across the stripe (in the spoil third, dug to the plate) stalls the lance: **the collar springs** | 35% on the stripe |
| **Bracket** (the Walker's hip gun) | As the Walker's ranging bracket: lenses lock, over and short puffs (70 in all) | Fire for effect at the puffs' midpoint, radius 2 / 4 | Leave the midpoint, take a wall, or be under the keel | 40% inner, 20% outer |
| **Shed** (the Loom) | The card drum turns and a thread card drops down the chute to hang behind it, 5 or 6 holes punched, threads lit to their grooves (read in 80) | Wire fences woven on the lit grooves across the loom third, standing 400 ticks | Plug holes to choose the fences. Plug **every** hole and the read misfires: **the clamps throw** | Walking through a fence: 20% and slowed |
| **Shuttle** (a sponson) | Its lid bangs open with a clack and smoke curls from its mouth; a spark line on the floor out from its flank (24) | A shuttle shot down the line, 1 wide, 20 blocks | Step off the line, or get in front of or behind it | 30% |
| **Stomp** (the Walker) | A foot lifts 2 blocks over a player who has stood under the keel 60 ticks (24 up, 6 down) | Ring of 2 blocks | Move off the ring | 30% |

**Kingpin.** It hangs 1.5 blocks under the keel, in melee reach from the floor, and takes hits only from inside the
dead zone (its pool: 8 on-band hits, scaled by group). Emptied, **the kingpin drops**.

**A coupling springs (the stagger).** Its engine's third goes slack (the lance hangs, the deck slumps, the jacquard
tips back), the Concord kneels (the Walker's kneel: the keel at 1.5 blocks) and the heart is in melee reach at x2 for
160 ticks; that third's attacks stop for 300 ticks. Then the coupling relocks with a clank (its `relock_*` tell, 40)
and is **cold for 600 ticks**: it cannot spring again until it warms. So a group that leans on one road waits; one
that works all three keeps it on its knees.

### Transition: the Split (at 60%)

The couplings blow one by one in jets of steam (the three-tone muster horn: the chant, the whistle, the siege horn).
The jacquard climbs its hoist chains to the gantry, the Abbot rolls off the deck onto the spoil, and the Walker walks
to the range third. 100 ticks, untargetable, no damage.

### Phase 2: the Muster (60% to 30%)

The three engines fight from their own thirds, each with its share of the bar (three segments, 10% of its health
each) and a short kit: **the Loom** (shed cards and shuttle passes from the gantry), **the Walker** (brackets and
mortars), **the Abbot** (Undercuts and spoil throws). The director keeps one wind-up at a time. An engine brought to
the bottom of its share **falls silent** (kneels, stalls, or drops its carriage) and stays down.

**The recouple** (the memorable moment). 900 ticks into the Muster, or when two engines have fallen silent, the
muster horn sounds and every engine still working makes for the cradle: the Walker strides, the Abbot rolls, the
Loom's trolley runs its beam, 160 ticks. **Keep one out with its own verb:** stall the Abbot in a trench, plug the
Loom's coupling card (a full card with the couple pattern drops; plug it all and it misreads), or drop the Walker's
kingpin from under it. An engine kept out is silent for the rest of the fight.

### Phase 3: Recoupled (30% to 0%)

The Concord couples again from whatever reached the cradle (`couple`, 100 ticks this time), 25% faster. Every third
that is missing takes its attacks and its armour with it: the heart takes 25% more per missing third. If none reached
the cradle, the heart rises from it alone, beating Resonance pulses (a ring every 60 ticks, 20%, jump it), and dies to
a few hits: the group took it apart. Couplings still spring as in phase 1. In phase 3 the Abbot's **Censer Sweep**
joins (a band 3 to 8 blocks out, crouch in a trench or stand under the chain; 30% and 60 ticks of fire).

## The memorable moment

**The recouple.** The horn, and three engines that have been fighting apart turn and march for the middle of the
yard at once. The group has 160 ticks and three different jobs in three places: a trench across the Abbot's road, a
card to fill under the gantry, a kingpin under a walking deck. Whatever it lets through comes back together in front
of it, piece by piece, the way it did at the start; whatever it kept out lies in its third, smoking. Every group fights
a different phase 3, and it chose which.

## Difficulty and fairness

- Every attack is one of the three engines' own, with its own tell; nothing new has to be learned except where the
  three roads stand. A player who beat the three knows every tell in this fight.
- One wind-up at a time; 40 ticks between tells; no stomp twice on one player within 40 ticks.
- The roads are in different places on purpose, and none needs more than two players: two diggers, two under the
  keel, two at the card.
- Cold couplings stop one road from carrying the fight; three roads keep any group's strengths useful.
- **The hardest combination and its way out.** Phase 3 with all three thirds back: a bracket on the range third, a
  lance down the spoil and a shed in the loom third. The director never lets the lance and the bracket overlap, and
  the dead zone under the keel is safe from both; the shed's fences only matter to those who cross the loom third.

## Adds

None of its own. In the Muster the three engines are the adds; the Abbot's Lay-brothers come with it (two at a time)
and tamp trenches as in its own fight.

## Resonance modes

**Dissonant:** the recouple comes twice (at 45% and at 20%), cold couplings warm in 900 ticks, and Adrenaline is on.
Dissonant-only Tinkers modifier: **Concord** (armour): for each other member of your company within 8 blocks, you take
4% less damage (12% at most). Drops only from a Dissonant Concord.
**Hollow counter: use the same road twice and it guards it.** A coupling sprung twice in a row by the same road (the
same trench line, the same player at the kingpin, the same plugger) is guarded the next time: the Abbot fills the
trench with its hopper's spoil, the kingpin sheathes, or the card drops with a guard plate. Same tells, marked red.

## Drops

| Drop | First kill | Repeat |
| --- | --- | --- |
| The three engines' Tinkers materials (engine bronze wire, gunmetal, drill carbide) | Half of each engine's first-kill count | A third of each engine's repeat count |
| Trophy part: **the coupling ring**, a Tinkers shield frame with its own model | One | Never |
| Apotheosis gem at the boss's level (mythic-eligible) | One per player, epic or better | One, rolled |
| Exile Core coins | 3 platinum per player | 1 platinum |
| Concord modifier (Dissonant and Hollow only) | One | One, 25% chance |

No finished gear and no new material: every material in it already has its role.

## Sound

| Event | What it is like |
| --- | --- |
| `boss.concord_engine.muster` | Three tones at once: the Abbot's chant, the Walker's whistle, the Loom's siege horn |
| `boss.concord_engine.couple` | A deep clank and a rising hum as each coupling locks; the three lights come up together |
| `boss.concord_engine.spring` | A coupling bursting open: a steel bang and a hiss of steam |
| `boss.concord_engine.relock` | A ratchet run and a clank home |
| The rest | The three engines' own sounds |

## Build plan

**Classes (Exile Frontier, `boss/concord/`):**
- `ConcordEngineEntity`: phase as synced data, three coupling states (locked, sprung, cold), the heart and kingpin
  parts, the stagger and relock; it borrows the three engines' attack classes (`WalkerGunnery`, the Abbot's Lance and
  the Loom's card reader) rather than copying them.
- `MusterDirector`: the fight's conductor across four entities: the split (despawn the Concord, spawn the three at
  their drop points with their shares, the Loom's gantry entity unhides its trolley), the one-wind-up rule, the
  recouple march and its keep-out checks, and the recouple (despawn whoever reached the cradle, spawn the Concord
  with what is missing recorded).
- `CouplingItem` x3 (clamp, kingpin, collar) dropped by the three engines; `MusterDaisBlock` (summon).
- Client: `ConcordEngineGeoModel` (the GeoModel duties above), renderer with the glow layer.

**Data:** entity type, sounds, lang (name, epithet, defeat line), loot table, the Muster Yard structure and its
placement between the three hangars (worldgen thread), bestiary page.

**Reused:** everything of the three engines: their parts, attacks, arena rules, assets and clips. New shared
primitive: **coupled bosses** (several boss entities that hand one fight and one bar between them), which the
Echoes could use too.

**GameTests:** each coupling springs only by its own condition; a cold coupling does not spring; the director never
lets two wind-ups overlap; the split hands the bar's remaining health to the three in equal shares; an engine kept out
of the recouple never joins phase 3, and the heart's multiplier counts the missing thirds; all three kept out leaves
the lone heart.

## Open questions

Defaults applied 2026-12-03 (recorded in `docs/progression/DESIGN-CALLS.md`), Ian to confirm:

1. **Where it sits.** Default: an optional Act 9 capstone, open once all three engines have fallen in the world; it
   gates nothing. Other options: (b) the real rung 9 boss, with the three as its rung's first wave; (c) a Recurrence
   or Afterlight encounter only.
2. **What it opens.** Default: nothing beyond its drops. If it should open something, the obvious slot is a CelesTech
   or Act 10 Reach shortcut.
3. **The name.** *The Concord Engine, Threefold Colossus*, or Ian's own.
