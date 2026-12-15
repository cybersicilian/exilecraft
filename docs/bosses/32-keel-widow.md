# The Keel Widow, the Ninth Wave

**Rung / act / level band:** side boss beside rung 5 (the Slag Regent, the Gale Orrery) / Act 5, the act of the Deep /
levels 36 to 45 (the Widow is level 43). **Fight:** 4 minutes (3 for a group that reads the swell, 6 or more for one
that fights her afloat), 2 phases (3 in Dissonant). **Status:** new (2026-12-14, by the calls dashboard's row csea-4:
"an original boss called from a ship, Act 5 or 6, with #3377's mob as its herald";
[#3504](https://github.com/cybersicilian/exilecraft/issues/3504)). Planning only: nothing of her is built.
**Signature verb:** strand her. She is the sea's while she swims and nobody's match there; she can be hurt in earnest
only while she lies aground, so draw her charge across the bank's crest in the trough of the swell and she beaches
herself until the next crest lifts her off.

**Lever (a condition, #1130):** she is stranded when her body rests on ground with less than three blocks of water
over it. The fight never asks what brought her there. She charges whatever is loudest and warmest on or over the
bank: a player wading the crest, a ship's bell rung on a moored hull, a servant, bait on a line, a spell's lure, a
contraption that thrashes the water. The bank is the arena's own shallows, but any shallows serve: a group that has
built a causeway, dropped the level with a Create pump inside the leash, or frozen a shelf under her has met the
condition at its honest cost.

## Who she is

A ray the size of a meeting hall, older than the Artificers' charts. The order's pilots called her the Ninth Wave,
because the ships she took went down in calm water to a swell nobody else saw. She sleeps on the open sea's banks,
the drowned hilltops where the bed rises to within a ship's draught of the air, and she takes the keel of anything
that anchors over her: the bottom timbers, bitten out whole, which is why the wrecks on her banks lie open like
shucked shells. Amp eels (#3377) are not her young but her attendants. They follow her as pilot fish follow a shark,
feeding on what she stuns, and a bank where the eels school thick and the water tastes of metal is a bank she is
under. The order never tamed her. They marked her banks with floats and steered round them, and the floats are still
there.

## Summon and arena

- **Where.** A **Drowned Bank**: a Wayworks landmark of the open sea (Act 5 ring), a shoal 40 blocks across whose
  crest lies two blocks under the surface, ringed by deep water, with a marker float (the wave 1 float,
  `SeaLandmarks.markerFloat`) chained to its crest and a keel-less wreck on its flank. Built by code like every sea
  landmark; no template. The bank is the arena, so no arena is conjured.
- **The herald.** Amp eels gather: the bank's habitat spawns them at three times the sea's rate, and from the day a
  group first enters Act 5 a bank within 96 blocks of a moored ship draws a school to the surface at dusk, sparking.
  That is the tell that she is home, for a group that has never heard of her.
- **The call.** She comes to a ship. Moor a vessel at the float (a boat tied to it, a raft, a Sable hull with an
  anchor down: anything that floats and is made fast within 8 blocks of the float), and lower the **Widow's Lure**
  over the side: a sounding lead baited with three amp eels' organs (a new drop from the eel, one in four) on a
  length of chain. Use it from the deck. The eels scatter, the water goes slack for 100 ticks, and she rises under
  the ship.
- **The ship.** Her first act is to take the keel: the moored vessel is knocked 12 blocks clear and holed (a boat or
  raft is returned as its item on the bank's crest; a Sable hull is shoved, not broken). The fight is not fought
  from the deck. It is fought wading the crest and swimming its flanks, with the Act 5 diving kit earning its place.
- **Leash and cheese.** She does not leave the bank's 48-block circle and nothing outside it hurts her. Pillars and
  towers are answered by Undertow (below), which pulls whatever stands in water toward her and breaks placed blocks
  that are not footed on the bed. Digging the bank away is allowed and costly: the crest is the only place she
  strands, so a group that lowers it has made its own fight harder, and one that raises a second crest has made it
  easier, at the price of hauling the stone out. Hollow mode rings the leash with a wall of standing water.

## The swell

The arena's clock, and the thing the fight teaches. A swell crosses the bank every 240 ticks. At its crest the water
over the bank is four deep and she swims it freely; in its trough the crest lies under one block of water for 80
ticks. The bank's top is laid with tidewater (`exile_wilderness:tidewater`, the block of the Tidal Flats), driven
here by the fight and not by the moon, so the players read the swell on the ground they stand on: bare and breathing
in the trough, a hand deep and rising before the crest. A low horn note from the marker float sounds 40 ticks before
each trough.

## Model

A manta in old bronze greens, 14 blocks across the wings and 9 long with a 10-block whip tail, 2 thick. Slate back
mottled like weathered copper, a pale belly with two rows of gill slits (the weak points, seen only when she is
aground and rolled), two horn-like head fins framing a mouth ringed with pale keel timbers she has not finished.
Twin rows of blue-white organ spots along the wings that brighten before a discharge. GeckoLib: the wings want long
blended flaps and a roll. Boxes only, Box UV, 1/16 texel. Multipart hitboxes: head, two wings, belly, tail.

## Animations

Idle glide (slow wing beat); bank and turn; **Breach** (clear of the water, belly shown, 30 ticks); **Charge** (wings
swept back); **Stranded** (wings slapping, rolled a quarter on her side, belly bared); **Lift-off** (the crest takes
her, a heave and a roll back); **Discharge** (wings rigid, spots white); **Tail whip**; death (she strands for good
as the swell fails, and the eels come in).

## Attacks

Every attack names its tell, its effect and the way out.

### Phase 1, Slack Water (100 to 50%)

1. **Keel Charge.** *Tell:* a bow wave and a rising hum for 40 ticks, aimed at her target on or over the bank.
   *Does:* a straight charge the width of her wings, heavy blunt damage and a throw. *Out:* step off her line. If
   her line crosses the crest in the trough she strands for 100 ticks (or until the crest returns): the lever.
2. **Discharge.** *Tell:* her spots brighten wing-tip to wing-root over 30 ticks, and the amp eels flee her.
   *Does:* a pulse through the water within 10 blocks: damage, a one-second lock of the legs, and it drains FE from
   worn and carried power as the eels' pulse does. *Out:* be out of the water (the bared crest in a trough, a
   float, a ladder), or wear bronze, which resists it as it resists the eels.
3. **Tail Whip.** *Tell:* the tail cocks back over her head for 20 ticks. *Does:* a 10-block arc behind her, bleed
   on the limb it hits. *Out:* stay off her tail, or under it: it passes over anything a block below the surface.
4. **Undertow.** *Tell:* the water over the bank visibly draws toward her for 30 ticks. *Does:* pulls swimmers and
   floating things 8 blocks toward her mouth and snaps unfooted placed blocks. *Out:* stand on the bed, or hold a
   chain or the float's mooring.

### Phase 2, the Ninth Wave (50 to 0%)

The memorable moment: at half health she breaches clear over the bank and comes down on its crest. The top two
blocks of the shoal shatter outward, the wreck slides off into the deep, and the crest is now a broken ring of
shallows round a pool. The swell quickens to 180 ticks and every ninth crest is a great one, six deep, that carries
anyone not holding on off the bank.

5. **Breach.** *Tell:* she dives and her shadow grows under one spot for 50 ticks. *Does:* she lands there: heavy
   damage in a 6-block circle and a wave that throws outward. *Out:* leave the shadow. A breach that lands on the
   ring in a trough strands her as a charge does.
6. **Eel Fall.** *Tell:* the school streams in behind a charge. *Does:* six amp eels harry the nearest player for
   15 seconds, then scatter. *Out:* kill them, or lead them through her next Discharge, which stuns them too.
7. Keel Charge now chains twice, the second line turning 60 degrees toward her target, and Discharge follows any
   stranding as she lifts off, so the group must be clear of the water as the crest returns.

### Dissonant (third phase, below 25%)

**Riptide.** The swell runs backwards for 20 seconds at a time: troughs become crests with the same horn, pitched
down. A group that has learned the horn by rote is caught; one that reads the tidewater under its feet is not.
Dissonant drop: the Tinkers modifier **Slackwater** (a strike on a target standing in water roots it for a moment).

**Hollow counter:** stand in one place through two troughs and her next charge is a feint that stops short of the
crest.

## Fairness

- Nothing lands without its tell and the horn; the swell is on a fixed clock and shown on the ground.
- She cannot be stranded by accident against the group: stranding only ever helps it.
- Afloat she takes one fifth damage, so ranged fire is a slow honest fallback and never the fight.
- After a throw or a leg lock, 40 ticks in which she picks another target.
- Damage types, each with a death line (#1483): `keel_widow_charge`, `keel_widow_discharge` (tagged
  `exile_core:resists/lightning`), `keel_widow_whip`, `keel_widow_breach`.

## Health and scaling

Solo base matched to the Slag Regent's figure in trials (`/exile trial`, [trials.md](trials.md)), scaled for the
group by `Scaling.partyHealthFactor`. Stranded she takes full damage on the belly and half elsewhere; afloat, one
fifth everywhere. A group that strands her on every third swell finishes in about four minutes.

## Drops

- **Widow's baleen**, her material, a few plates: flexible and salt-proof. Its Tinkers trait is the lesson, **Ebb**:
  more damage to a target with its feet on the ground and none of its body in water it could swim in.
- **A keel timber**, bitten, as trophy and wall decor.
- **The Widow's organ, stilled**, for the bestiary page and the Recurrence.
- Her bestiary page (kind `boss`) and a boss share row. Beads, by the pack's rule. No gear.

## Checked against the ladder

- *Lead its burrow* (the Mossback) and *quench it* (the Keeper) also bring a boss to a place. Here the place is a
  time: the crest is shallow only in the trough, so the lesson is reading the water, which no other rung asks.
- *Haul it out of the sky* (the Dragon) is a winch and a crew; nothing here is hauled.
- *Make it overreach* (the Leviathan) is about her body's length, not the ground under it.
- Her Discharge shares the amp eel's rule (bronze resists) on purpose: Act 3's lesson pays off at Act 5.

## Build

1. The Drowned Bank landmark (Exile Wilderness, `SeaLandmarks`; `LandmarkKind` row with `seabed()`), its eel
   habitat, and the eel organ drop and the Widow's Lure (Frontier).
2. The swell: a fight-driven tide on the bank's tidewater (`TidewaterBlock.step` already takes the level to move
   toward) and the float's horn.
3. Slice 1: entity, multipart boxes, stand-in model, Keel Charge, stranding, the health rules. `/exile boss
   keel_widow trial`.
4. Slice 2: the rest of phase 1, phase 2's breach scene and the broken ring, Dissonant, Hollow.
5. Model, clips, sounds, damage types, loot, bestiary, share row, Reckoning Board stays without her (side boss).

## Open questions

- Sable hulls: is shoving one clear enough, or should her first strike hole it for real?
- Should the first kill chart the other Drowned Banks, as the Lighthouse log charts wrecks?
