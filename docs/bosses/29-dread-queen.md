# The Dread Queen, Pallid Majesty

**Rung / act / level band:** Act 6 side boss, in the Dread Land beside the Warden and the Dread Lich (not a ladder
gate, so it stays off the Reckoning Board). Levels 450 to 550, fought at level 500. **Fight:** 4 to 5 minutes,
3 phases (Dissonant adds a fourth). **Status:** new (2026-12-06). Ian: "Dread bosses first" (#2497). It comes from Ice
and Fire (`iceandfire:dread_queen`, with its dread knights and dread horses), whose fight is replaced whole: only the
name, the court and the horse-and-banner look are kept.
**Signature verb:** unhorse her standards. Her power is her court. Four knights ride the hall at a gallop, each
carrying one of her standards, and while any flies she is Commanding: she takes a fifth of the damage and nothing
staggers her. Knock a bearer out of the saddle and his standard falls.

**Lever (a condition, #1130):** a standard is *struck* when its bearer is out of the saddle and the cloth touches
the ground. Any way of unseating counts: a blow with knockback, a grapple's pull (Tinkers' grapple), a thrown net, a
blast, a placed block in the horse's path, killing the horse. It never asks who did it. A struck standard lies for 12
seconds; a knight raises it again unless a player **takes the colours** (a hand hold, 2 seconds), which ends it.
Riding in pairs, a standard is struck only when both its seats are empty at once: a lone knight on foot climbs back
after his 12 seconds and nothing is struck.

## Who she is

The dread dead keep a court, and the Queen is the only one of them who ever wanted a crown more than a corpse. She
did not die queen: she was a seneschal who kept the king's seals, and when he fell she sealed the hall on herself
and learned what a court is. A court is people who ride when told. Ledger margin: "No standards, no court. No
court, a pale woman with a sword."

## Summon and arena

- **Where.** **The Hall of Standards**, a ruined dread-stone keep in the Dread Land, one per region, placed by the
  structure pipeline ([structures-from-models.md](../structures-from-models.md)).
- **The call.** The **Seal of the Seneschal**, a signet found in the keep's treasury (loot, never crafted), pressed into
  the wax of the empty throne. The throne's dust lifts, the four stable doors open and the riders come out at a walk.
  A summoner takes its own act's materials.
- **The hall.** An oval 56 by 36 blocks, flagstone floor, 14 high, a track worn round the throne dais 6 wide where
  the riders circle. Six pillars (3x3) stand in the inner field and are the cover from the charge.
- **Arena rule and anti-cheese.**
  - *Leash:* she never leaves the hall; carried out, she is back on the dais at once, healing 1% a second.
  - *Height:* a player on a placed tower is struck by the Crown Bolt until it falls (placed blocks only). The riders
    cannot enter the pillars' footprint, so cover is real but the track is not.
  - *Placed blocks* crumble to dust 400 ticks after placement (`FightBlocks`), except a block set in the track to
    stop a horse, which counts (the lever) and lasts 600.
  - *Creativity is allowed:* grapples, nets, servants and blasts all unseat.
- **Reset.** No player in the hall for 300 ticks: the standards re-hang, the riders stable, she heals to full, and the
  seal returns to the throne (a kill spends it).
- **Hollow** closes the stable doors and the main door with a banner that lets nothing out.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** **At rest** she holds court on the dais,
and in the stables the horses stamp and the knights stand to. **In the fight** candles near her gutter low as she
passes and burn up again, never out, so the hall keeps the light the riders are read by.

## Model

**Silhouette in one line:** a tall, pale queen in a black gown and a crown of iron spikes, a long thin sword and a
staff with a hanging skull, seated on a throne of dread stone; the riders are armoured knights on black horses, each
with a banner pole taller than the knight.

- **Size:** the Queen 3.6 blocks standing; the throne 6; each standard pole 5. GeckoLib 4.9.5 (README § Building a
  boss's look), rigged with `geo_rig.py`: many bones for the gown and four riders.
- **Part tree:** `root` > `throne`; `body` > `gown` (three tiers) > `train`; `neck` > `head` > `crown`; `arm_l`
  (staff), `arm_r` (sword). Each rider: `horse` (body, neck, head, four legs, barding), `knight`, `pole` > `cloth`.
- **Hands** (2026-12-16): long pale hands of four jointed fingers and a thumb (`glove.py`), the left shut on the staff
  and the right on the sword in every clip (`boss_hands.py`). The staff used to hang from the left one by a bracket.
- **Texture:** one 1024² sheet for her and one for the riders. Ramps: `dread_stone`, `pallor` (cold blue-white skin),
  `iron_crown`, `court_cloth` (four dyes: one per court, so each standard is known on sight), `black_horse`.
- **Glow layer:** her eyes, the crown's points, the skull at the staff, each standard's cloth while it flies.
- **Parts:** Monster Expansion parts on the bones (`PartedBoss`, `PartedMob` for the riders). The `crown` takes ×0.3 and
  cracks in phase 2; the `sword` arm is organic and in phase 3 **breaks to a stump**, ending Sweep on that side
  (Limbs); each `horse` has legs as parts (a broken foreleg throws its rider: a second way to unseat). The `pole` is a
  clang part (×0).
- **Damage reads from afar:** the gown tears, the crown loses points, and each fallen standard is a visible gap.

## Animations

Her clips (`DreadQueenRig.Act`, events 110 up, clear of the finisher's 100-103). Each blow has a `_standing` twin from
the standing pose (events 116-118, 121), played once the throne has broken.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| `rise` | summon scene, event 110 | 90 | the throne's dust lifts, she opens her eyes, the stable doors swing |
| `idle` | loop | 60 | seated, breathing, the staff's skull swinging |
| `sweep` | event 111 | 36 | the sword drawn back, then swept in an arc, a follow-through and settle |
| `sweep_left` | event 119 | 36 | the same sweep with the staff, once the sword arm is a stump |
| `bolt_windup` | event 112 | 30 | the staff lifts, the skull lights, the bolt looses |
| `command` | event 113 | 36 | she points; the throne's reach runs out along the lane |
| `stagger` | event 120 | 40 | a rider unseated or a part struck off her: she reels back in the seat |
| `descend` | event 114 | 60 | she stands, the throne cracks, she steps down |
| `stand`, `walk` | loop | 60, 40 | standing, and walking once she is off the throne |
| `review` | event 115 | 140 | every standard flies; she watches the riders form a single file |
| `knight` | finisher | 60 | she lifts the held player on her sword over the court and brings them down |
| `death` | death | 110 | the crown falls, she settles on the dais, the standards go slack |

Bespoke particles: `dread_queen:crown_ash`, `dread_queen:banner_dust`, `dread_queen:hoof_spark`. Own projectile:
`dread_queen:crown_bolt`, never the mod's. No vanilla stand-ins.

## Rider animations

The riders' own clips (`DreadRiderEntity`, events 110-112), on their own model, `dread_rider`.

| Clip | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| `idle` | loop | 40 | the horse at a walk, the knight upright with the standard |
| `charge` | loop | 36 | a full gallop down the lane, the pole couched; its speed follows the stride |
| `shy` | event 112 | 16 | the horse shies from a blow |
| `unseat` | event 110 | 32 | the knight falls from the saddle, the pole drops and lies |
| `reraise` | event 111 | 40 | the knight climbs back and lifts the pole again |
| `death` | death | 60 | horse and knight go down together |

## Attacks

Damage is a share of an on-band player's health; every tell holds at least the Act 6 minimum.
**The tension:** the verb sends players onto the track where the riders gallop.

### Phase 1, the Court (100 to 65%)

Four standards fly. She is Commanding.
- **Sweep:** a 160° sword arc from the dais, 22-tick tell, 16%. Her dais range is short: stay off it.
- **Crown Bolt:** a dark bolt at a player, 20-tick tell (skull lights), 12%; it can be struck out of the air.
- **Command:** two dread thralls climb from the floor at the walls. They die fast and their hits on her count for nothing.
- **The Charge:** the riders wheel into a line, **a hoofbeat count of three**, and gallop a 4-wide lane across the hall,
  26-tick tell (dust lane), 18%. Cross it, or stand behind a pillar.
- **Unseated:** a struck standard makes her stagger for 40 ticks at ×1.5 and the bearer fights on foot for 12 seconds,
  then re-mounts if the colours were not taken.

### Phase 2, the Levy (65 to 30%)

The crown cracks. The riders now ride in pairs, two to a standard, so a standard needs both seats emptied.
- **Throne's Reach:** a line of black light along the floor from the dais, 28-tick tell, 20%. Step across it sideways.
- **Call the Banners:** a fallen standard is raised by the nearest thrall at once unless the colours are taken: a
  player must pick up the cloth to end it.
- **The Charge**, now in two lanes. A rider cannot cross a placed block: the lever.

### Phase 3, the Last Stand (30 to 0%)

The throne cracks and she descends. She is no longer Commanding while no standard flies.
- The sword arm breaks to a stump (if it hasn't): Sweep only on the left.
- **The Review** (set piece, once, at 15%): see below.

### Dissonant (fourth phase)

**Four Courts, Four Colours:** each standard is a colour and a lane. A court's lane charges only on its own rider's
colour; the group must unhorse the colour called aloud by the horn, each time.

**Hollow counter:** if all four standards fall in one phase, the keep's door seals behind a fifth rider with a white
standard (shown on the dais) and she is Commanding again, once. The change is shown, never silent.

## The memorable moment

**The Review** (15%). She descends the last step, raises the sword, and every standard in the hall flies at once, a
fifth in white. The riders form a single file and ride the track at a full gallop under a drum of seven hoofbeats,
each pass leaving a heartbeat's gap. The group has the length of the drum: each rider unseated in the pass is
a standard down, and each standard down is 100 ticks of her helpless on the dais (they stack). All five down is usually
the kill. The hoofbeat is the tell: no hidden timer.

## Difficulty and fairness

- Every attack has a tell with a tick count; the largest single hit is 20% (Throne's Reach).
- **A first attempt** dies on the Charge: players stand on the track. **Mastery** is baiting a rider into a placed
  block or a grapple's pull and finishing two standards in one pass.
- **The hardest combination** is the Charge with Throne's Reach across it. The way out: the lane has a 1-block gap
  beside each pillar, and the line of light crosses once; step through the pillar's lee.
- A standard bearer's flank is open to a grapple; her back is a dead angle.
- **Solo:** the riders ride in singles, and a struck standard lies 16 seconds. **Eight:** a second Charge lane opens in
  phase 1 and the pairs ride from phase 1.

## Adds

Dread thralls from Command (two at a time, cap six) and the riders themselves (four knights and four horses, up to
five in the Review). The mod's thrall, knight and horse models are reused; their behaviour is ours.

## Resonance modes

See Dissonant above. The Dissonant-only Tinkers modifier drop is **Levied** (a binding modifier): a foe struck while
it is mounted takes a fifth more.

## Drops

- **Dreadvelvet**, her material (below), as a few bolts: the boss's lesson as a trait.
- **The Seneschal's Crown**, a trophy and wall decor.
- **The Seal, cracked**, for her bestiary page and the Recurrence.
- Her bestiary page (kind `boss`, scholarly voice), and a boss share row in `exile/boss_shares/`. No gear drops.

### Dreadvelvet: her material

**Role: Heraldry.** A foe you strike is marked for 6 seconds, and the next blow an *ally* lands on it strikes a third
harder, once. A Tinkers armour plating or binding material, Act 6.
- Not the Warden's Echolocation, the Selenarch's Unmoored or Weighing's stagger: it asks a second person and costs the
  wielder nothing. Nothing on the roster rewards a team's focus.
- It is the cloth of her standards. Its row goes in [material-roles.md](../progression/material-roles.md) with the
  build issue.

## Sound

`dread_queen.rise` (a throne scraping), `.sweep`, `.bolt`, `.command` (a low horn), `.charge` (three hoofbeats then a
gallop), `.unseat` (a clatter and a whinny), `.review` (a seven-beat drum), `.death`. A standard's cloth snaps in the wind
when it is struck, loud enough to hear across the hall.

## Checked against the ladder

- **Verb:** no other boss is beaten by who rides what. The Crane Foreman's booms are made to cross, the Iron
  Harrier is stalled, the Selenarch is pushed and the Gale Orrery is sheltered from. Unseating a rider works no arena
  device: the horse and the pole are her body.
- **Command** raises adds as Anu's Call the Embalmed does and the Lich's Raise the Shallow does; none is a swallow or
  a grab.
- **The Charge** is a lane, as the Foundry Keeper's and the Slag Regent's are; it differs in that the lane can be
  *blocked by a placed block*: the lever.
- **Epithet:** *Pallid Majesty*. No word repeats on the roster.

## Finisher

**Knighted.** She points the sword and a spent player is held in the air on it as the court bows; then she lets them
fall on the dais. It uses the shared tell. **Freed by** unseating any rider (her verb): the held player is dropped.

## Build plan

**Built, slice 2 (2026-12-10 and 2026-12-13, #3113, not compiled).** In `boss/dreadqueen/`:

- **Command** (`DreadThralls`): she points (24 ticks) and two dread thralls climb out at the walls, on the players'
  side, up to six standing: Ice and Fire's `dread_thrall` when that mod is loaded, zombies otherwise. Their blows on
  her count for nothing. They come from `boss/RaisedAdds`, the shared helper for marked and capped adds.
- **The courts** (`DreadCourts`): four colours (crimson, azure, gold, green), each rider's cloth glowing in its dye.
  A standard flies while any of its riders is in the saddle and is struck when its last seat empties; only then does
  she stagger. The unseated knight fights on foot (Ice and Fire's `dread_knight`, a wither skeleton otherwise) for 12
  seconds (16 solo), then climbs back. **Taking the colours** is a hand hold: stand at the fallen cloth for 2 seconds
  and the standard is gone for good, knight and horse with it. **Call the Banners** (phase 2 on): the nearest thrall
  makes for the cloth and the riders are back up when it gets there. **The Levy** (the phase 2 beat) calls every court
  out afresh, two to a standard unless one player fights alone; eight players get the pairs and the second lane from
  the start.
- **The Charge** rides two lanes from the Levy on. Only a block a player set during the fight throws the horse; the
  hall's own stone (a pillar, the wall) just stops it, so the pillars are cover and not a free unseating.
- **The Review** (`DreadReview`), once, at 15% in the Last Stand: every standard flies, a fifth in white; the file
  forms over two beats and rides the track under seven hoofbeats 20 ticks apart; each rider down in the pass is 100
  ticks of her helpless after it.
- **Dissonant's Four Courts** (phase 4): the horn calls one colour at a time, one to four blasts, the dais and that
  court wreathed in its dye. Only that court charges and only its fall staggers her; another colour unhorsed is back
  up at once. **Hollow's counter:** the first time all four standards are down at once, a fifth rider comes out under
  white and she is Commanding again.
- **Placed blocks** (`DreadPlaced`): a block a player sets in the hall crumbles after 400 ticks, 600 in the track.
  **Height:** a player on a tower of set blocks is the Crown Bolt's mark, and the block under them crumbles at each
  bolt until the tower is down.
- **The arena:** the Hall of Standards is built in code (`HallOfStandards`, one block rule for the world's structure
  piece `DreadHalls`, tests and operators), placed in snowy and taiga biomes one per region. **The Seal of the
  Seneschal** lies in its treasury and is pressed into the seat of the empty throne (`SealOfTheSeneschalItem`). The
  leash sets her back on the dais at once and heals 1% a second for 5 seconds. A hall empty 300 ticks resets: riders
  stabled, set blocks crumbled, the empty throne and the seal back on the dais.
- **Knighted standing:** her finisher's four clips have `_standing` twins cut from `knight_standing`
  (`FrontierBoss.finisherClip`).
- **The horses' wounded gait:** a horse with a broken foreleg hobbles on three legs (`hobble_left`, `hobble_right`)
  at half pace once its knight is up, is not sent to charge, and mends 200 ticks later.
- **Drops and data:** the Seal, cracked (core), Dreadvelvet, the Seneschal's Crown, 9 to 18 topaz beads, and Levied in Dissonant
  (`exile_tinkers:levied`); Heraldry is `exile_tinkers:heraldry`. Her bestiary page, boss share row and
  `entity.dread_queen.*` sounds (vanilla stand-ins in `sounds.json`).
- **GameTests** (`DreadQueenGameTest`): an unseating frees Knighted and staggers her; a hand on the cloth takes the
  colours; a set block throws the horse and stone only stops it; the Review reckons each rider down; the hall's plan
  keeps its seat, track, pillars, stable doors and chest.

**Still owed:** her own `.ogg` sounds; item sprites for the Seal, the cracked Seal, Dreadvelvet and the Crown (vanilla
stand-ins now); Dreadvelvet's Tinkers part sprites (`gen_material_parts.py` needs the Tinkers jar; the material data is built, #3455:
binding, maille and plating, tier 4, trait Heraldry);
the trophy's wall mount; a first compile and a play check.

Entity `exile_frontier:dread_queen` (replacing `iceandfire:dread_queen` in the Hall of Standards), a `FrontierBoss` with
a `Standards` set (four riders, four poles, each state), reuse of `AttackDirector`, `GroundMark` and `FightBlocks`;
the riders are `PartedMob`s. Data: `boss_particles/dread_queen.json`, `boss_shares`, a bestiary page, the loot rows.
Build issue: [#2537](https://github.com/cybersicilian/exilecraft/issues/2537). Planning only until Ian schedules it.

## Open questions

1. **Do the Lich and Queen share a Dread Land region, or sit apart?** Default: apart, one of each per region.
2. **Does the Warden's Act 6 reward open the Dread Land?** Default: no; the Dread Land is reached from the Echo Age
   onward, and the register and seal are found in its mausoleums and keep.
