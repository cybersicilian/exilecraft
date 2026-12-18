# The Dread Lich, Withered Conjurer

**Rung / act / level band:** Act 6 side boss, lord of the Fortress of Solitude in the Welkin over the Hardlands
(moved there from the Dread Land's Sepulchre on 2026-12-17, below; not a ladder gate, so it stays off the Reckoning
Board). Levels 450 to 550, fought at level 500. **Fight:** 4 to 5 minutes, 3 phases (Dissonant adds a
fourth). **Status:** new (2026-12-06). Ian: "Dread bosses first" (#2497), after Ice and Fire joined the pack. It comes
from Ice and Fire (`iceandfire:dread_lich`), whose fight is replaced whole: only the name, the Dread Land and the
skeleton-conjurer idea are kept.
**Signature verb:** close the lid on him. The Lich cannot be killed where he stands: each time he is broken he
dissolves to ash and re-forms from one of nine graves. Close the lid of the grave he is making for and he re-forms
spent, in the open.

**Lever (a condition, #1130):** a grave counts as *closed* when its lid block is shut when he re-forms. A hand does it
(hold use on the lid for 2 seconds), and so does a servant, a piston, a placed block or a thrown item that falls on
it: the condition is the lid, never who shut it. A grave he re-forms from while closed fails: he is **Unmade** (below).

## Who he is

Before the Dread Land was a land it was a graveyard, and the first dead were its tenants. The Lich was the sexton who
learned that the dead will rise for anyone who knows their names, and stopped digging. He is not angry. He is
tidy: he keeps the register of everyone buried here and raises each when the book is open. Ledger margin: "Shut the
book on him and he has no one to call."

## Summon and arena

**Moved to the Fortress of Solitude (2026-12-17).** Ian asked for a fortress "where the Lich Lord and his vampire
lieutenants reign", and then, of a second lich invented for it: "Can't you move the lich boss we already have
designed?" So the Dread Lich is that lord, and the pack has one lich. His fight, model, sounds, drops, level band and
act are unchanged; only where he stands and what calls him moved
([places/fortress-of-solitude.md](../places/fortress-of-solitude.md)):

- **Where.** **The Pale Court**, raised behind the keep, level with its belfry, when he is called
  (`boss/lichlord/PaleCourt`): a deck 22 blocks out, laid out as the Sepulchre's court is, with his nine lidded
  graves three by three (8 apart, pits 2 deep) round its middle and eight headstones for cover. He reads the graves
  as the court's own, exactly as he does in the Sepulchre. The floor is dark flagstone with pale tile round each
  grave, on a ring 17 out and at the rim; a parapet with bone merlons runs round the edge, open where the railed
  bridge from the belfry comes in. It stays once raised.
- **The call.** A lieutenant's **Signet**, or the **Sexton's Register** (still found in Ice and Fire's mausoleum
  chests), pressed into the arm of the throne in the fortress's sanctum (`LichThroneBlock`). It stays in the throne
  through a reset, where a bare hand calls him again, and a kill spends it.
- **The Sepulchre no longer generates** (its structure set is removed). The template, the lectern and `Sepulchre.call`
  are kept, so a Sepulchre already standing in a world, or one placed by hand, still calls him.
- **The prisoners (2026-12-17).** Four gibbets stand on the court's rim, a prisoner in each
  (`boss/lichlord/GibbetBlock`, `CourtPrisoner`). Three blows on a lock free one for 40 seconds: they walk to the
  nearest open grave and push its lid shut as a hand would, one lid every five seconds. A lid shut by anything is a
  closed lid (the rule below), so this is his own lever with more hands on it, not a second one. They never strike
  him; he and his dead can kill them. A court raised again has them back.
- **Not carried over** from the invented Lich Lord: blows halved on players who have company, healing from players
  who are alone, lieutenants joining his fight, the rib wall, the banishment islet, the dark phase, the court
  sinking, and that boss's drops. Each would replace or drown his own verb; the reasons are in
  [places/fortress-of-solitude.md](../places/fortress-of-solitude.md) § Kept and cut. All of it is in git at
  `da4ccacf6e` (`docs/bosses/33-lich-lord.md`).

What follows is his arena as first planned, in the Sepulchre; the court's measures and rules hold on the Pale Court.

- **Where.** **The Sepulchre**, a sunken crypt court at the middle of a Dread Land graveyard, one per Dread Land
  region, placed by the structure pipeline ([structures-from-models.md](../structures-from-models.md)).
- **The call.** The **Sexton's Register**, a ledger found in the Dread Land's mausoleums (loot, never crafted), laid
  open on the crypt's lectern. The lectern's page turns by itself, the nine lids rattle, and he walks out of the
  central tomb over 80 ticks. A summoner takes its own act's materials.
- **The court.** 40 by 40 blocks, dread stone floor, 12 high. Nine graves in a ring of three by three, each with a
  lid you can see move. Eight headstones (2 high) are the only cover.
- **Arena rule and anti-cheese.**
  - *Leash:* he never leaves the court; carried out, he dissolves and re-forms at a grave at once, healing 1% a second.
  - *Height and digging:* ash (his dissolving) fills any pillar taller than 4 blocks and any hole deeper than 2;
    placed blocks crumble to bone dust 400 ticks after placement (`FightBlocks`). The graves and floor are protected.
  - *Creativity is allowed:* a lid shut by any contraption is a closed lid (the lever).
- **Reset.** No player in the court for 300 ticks: the lids open, he re-forms whole and the register returns to the
  lectern (a kill spends it).
- **Hollow** seals the court's stair with a slab that lets nothing out.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** The floor and graves are protected; the ash
that fills towers and holes is the rule above, not wreck. **At rest** he walks his grave rows reading the names, and
the lids rattle as he passes (they don't open). **In the fight** ash drifts from his robes where he walks, a pale
trail; the floor never changes.

## Model

**Silhouette in one line:** a hunched five-block skeleton in a hooded robe of grey funeral linen gone to rags, a
black-iron ribcage showing through, a cold-blue flame for a face, a tall staff topped with a hanging lantern.

- **Size:** 5 blocks to the crown of the hood. GeckoLib 4.9.5 (README § Building a boss's look), rigged with
  `geo_rig.py`: many bones for the robe and a long blended dissolve chain, which keyframes do badly.
- **Part tree:** `root` > `body` > `ribs`, `robe` (three tiers), `neck` > `head` > `flame` (the face), `hood`; `arm_l`,
  `arm_r` (two bones each) > `hand_r` > `staff` > `lantern`; `chain` (a loop of keys at the belt).
- **Texture:** one 1024² sheet. Ramps: `funeral_linen` (grey to brown, frayed), `black_iron` (ribs), `grave_flame`
  (cold blue to white).
- **Glow layer:** the face flame, the lantern, the nine lids' inscription as they open.
- **Parts:** Monster Expansion parts on the bones (`PartedBoss`). The `ribs` are a ×0.3 plate that cracks off in
  phase 2 showing the flame behind (×1.5). The `staff` is a part with health: broken, Raise the Shallow is gone. The
  `lantern` takes ×1.0 and a hit on it reads from afar. Arms are organic: linen tears, then they wound. In phase 3
  the **right arm breaks to a stump**, which ends Cold Skull (Limbs).
- **Damage reads from afar:** the robe tears tier by tier, the ribs crack, and the flame gutters low.

## Animations

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| `rise` | summon scene | 80 | the central tomb lid slides, he stands out of it, linen unrolling |
| `idle` | loop | 60 | sways, the lantern swinging, the flame flickering |
| `skull_windup` | event 90 | 20 | the staff lifts, the lantern flares |
| `chill` | event 91 | 24 | both arms sweep out, a cold fan spreads |
| `raise` | event 92 | 26 | the staff strikes the floor, lids rattle |
| `dissolve` | event 93 | 30 | he comes apart into ash that streams to the graves |
| `reform` | event 94 | 40 | the ash gathers over the chosen grave and he stands |
| `unmade` | event 95 | 30 | the re-forming fails: he falls in a heap of bones and kneels in it |
| `rollcall` | event 96 | 120 | he opens the register and reads, and each lid slams open on a beat |
| `death` | event 97 | 100 | the flame goes out and the robe drops, empty |

Bespoke particles: `dread_lich:grave_fire`, `dread_lich:bone_dust`, `dread_lich:cold_wisp`. Own projectile:
`dread_lich:cold_skull`, never the mod's. No vanilla stand-ins.

## Attacks

Damage is a share of an on-band player's health; every tell holds at least the Act 6 minimum.
**The tension:** the verb sends players to the graves, and his attacks punish standing at a grave.

### Phase 1, the Register (100 to 65%)

- **Cold Skull:** a slow blue skull, 20-tick tell (staff lifts), 12%. It homes and can be struck out of the air by any
  hit; it fades after 4 seconds.
- **Chill:** a 100° cone, 24-tick tell, 16%, slows 3 seconds. Step behind a headstone.
- **Raise the Shallow:** the dead of two open graves climb out as skeletons (the mod's), 26-tick tell. Shutting a
  grave's lid sends its dead back. They die fast and their hits on his body count for nothing.
- **He is not hit here:** in phase 1 he is ×0.5 while any lid is open: shutting lids is how the group gets to him.

### Phase 2, the Roll (65 to 30%)

The ribs crack off. A lid now takes 1.5 seconds to shut.
- **Ossuary Rain:** bone shards fall in four marked circles, 30-tick tell, 14%. Stand outside.
- **Dissolve:** at 65% he comes apart (30 ticks). Ghost-fire runs over the graves for 5 seconds, **nine, then three,
  then one lit**: the three he might re-form at show at the 3-second mark, the one at 5 seconds. Close the lid of
  every lit grave before it settles.
  - Closed: he re-forms **Unmade**: stunned 100 ticks, ×2.5, no heal.
  - Open: he re-forms whole and heals 8% (once per dissolve).
- **Wail of Names:** a ring from him outward, 28-tick tell, 18%. Jump or find the gap.

### Phase 3, the Last Page (30 to 0%)

The robe is in tatters, the flame small and white.
- The right arm breaks to a stump (if it hasn't): Cold Skull is gone.
- Two dissolves: at 30% and at 12%. The second lights **two** graves at 3 seconds and one more at 5.
- **The Roll Call** (set piece, once, at 20%): see below.

### Dissonant (fourth phase)

**Borrowed Lids:** he re-forms from a grave the group closed *last*, so a shut lid is no safe answer to the next
dissolve: they reopen one lid each dissolve by themselves and the group must shut the one he lights.

**Hollow counter:** if he is Unmade twice in one phase he reads from the register instead and the lids shut on their own,
once, for the rest of the phase. The change is shown, never silent.
*Built provisionally (#3201, Ian's call pending; reversible):* read as the counter to a group that farms Unmakes. At
his second Unmaking in one phase in a Hollow world he reads from the register (a page turn and a line on every
screen), and for the rest of that phase shut lids no longer bind him: he re-forms whole however they lie.

## The memorable moment

**The Roll Call** (20%). The ash settles, the lectern-sized register opens in his hands and he reads. On a slow drum
count of nine the lids slam open one after another, a wraith pouring out of each and drifting to him. A wraith that
reaches him heals him 1%. The group has the nine beats and a few more: shut a lid and its wraith is drawn back in. The
drum is the tell: no hidden timer. Closing six or more leaves him Unmade at the end of the reading, which is
usually the kill.

## Difficulty and fairness

- Every attack has a tell with a tick count; the largest single hit is 18% (Wail of Names).
- **A first attempt** dies to the first dissolve: players chase the wrong graves, or only the lit one, and he re-forms
  healed. **Mastery** is splitting the group before he dissolves so each takes a grave.
- **The hardest combination** is Wail of Names while the dissolve's last grave lights. The way out: shut the grave on
  the beat after the ring passes; the re-form takes 40 ticks.
- His back is a dead angle, where a solo player can rest a beat.
- **Solo:** the first lit grave is shown at 4 seconds, not 3, so one player can reach three. **Eight:** a second grave
  lights in each dissolve and the lid takes 1 second.

## Adds

Skeletons from Raise the Shallow (two at a time, cap six) and the Roll Call's wraiths (nine, one per lid, a small
box model each). The mod's skeleton and wraith models are reused; their behaviour is ours.

## Resonance modes

See Dissonant above. The Dissonant-only Tinkers modifier drop is **Interred** (a head modifier): a foe struck while it
stands in a pit or a doorway takes a fifth more.

## Drops

- **Gravewax**, his material (below), as a few ingots: the boss's lesson as a trait.
- **The Sexton's Hood**, a trophy and wall decor.
- **The Register, shut**, for his bestiary page and the Recurrence.
- His bestiary page (kind `boss`, scholarly voice), and a boss share row in `exile/boss_shares/`. No gear drops.

### Gravewax: his material

**Role: Hush.** A foe struck by it cannot heal for 4 seconds: regeneration, potions, lifesteal and its own mending all
stop. A Tinkers head or binding material, Act 6.
- Not Necrotic (heals the wielder), Withering (a wither effect), or the Sculk bone's Echolocation. Nothing in the
  roster stops a foe's healing.
- It is the wax of the Sexton's candles, which burn without a wick and are never put out. Its row goes in
  [material-roles.md](../progression/material-roles.md) with the build issue.

## Sound

`dread_lich.rise` (a stone lid dragged), `.skull` (a low choir note), `.chill` (a breath in), `.dissolve` (dry rattle
to hush), `.reform` (bones clicking in), `.unmade` (a clatter), `.rollcall` (a drum, nine strokes), `.death`. Each
lid has its own creak so the ear tells which is moving.

## Checked against the ladder

- **Verb:** no other boss is beaten by shutting something. The Matriarch snaps pegs, the Regent's dampers are cranked,
  Kaplan's keys are cut, Anu's beam is tipped by where you strike. Shutting a lid works no arena device: the grave is
  his body. It is closed by choosing *where he will be*, as no other fight has the boss move without moving.
- **Dissolve** is not the Archon's Count (it puts players back) or the Echoes' Fall (it shows blows early): it
  hides *him*, then shows where.
- **Raise the Shallow** raises adds as Anu's Call the Embalmed does; neither is a swallow or a grab.
- **Epithet:** *Withered Conjurer*. No word repeats on the roster.

## Finisher

**Entomb.** He points the staff at a spent player and the nearest open lid drags them under; he shuts it. It uses the
shared tell. **Freed by** shutting a *different* lid (his verb): the freed player is thrown out of the grave they were
in.

## Build plan

Entity `exile_frontier:dread_lich` (replacing `iceandfire:dread_lich` in the Sepulchre), a `FrontierBoss` with a
`GraveSet` (nine lid blocks and their state), reuse of `AttackDirector`, `GroundMark` and `FightBlocks`. Data:
`boss_ladder` (no row: side boss), `boss_particles/dread_lich.json`, `boss_shares`, a bestiary page, the loot rows.
Build issue: [#2536](https://github.com/cybersicilian/exilecraft/issues/2536). Planning only until Ian schedules it.

**Built, slice 2 (2026-12-10, #3106, not yet compiled).** Raise the Shallow: `ShallowDead` raises the mod's
skeletons from the two open graves nearest the players (cap six, tagged with their grave, no drops). Shutting a lid
draws its dead back in. Their blows on him count for nothing, and all of them go when the staff breaks, he falls or the
court resets. Dissonant's Borrowed Lids: the lid shut last opens itself as a dissolve begins, and that grave is the one
he settles on. With eight or more players a second grave lights at the dissolve's end. `DreadLichGameTest` covers both
dissolve outcomes.

**Built, slice 3 (2026-12-13, [#3201](https://github.com/cybersicilian/exilecraft/issues/3201), not yet compiled).**
- **The Sepulchre** is a template (`tools/structures/sepulchre.py`, structure `exile_frontier:sepulchre`): a sunken
  court 41 by 41 and 12 high, nine lidded graves, eight headstones, the lectern on the north side and a stair through
  the south wall. It stands in snowy and taiga biomes until the Dread Land has its own.
- **The lids move** (`GraveLidBlock`, four stages you can see): a use, a thrown item or a block set in its place shuts
  one. The slide is 10 ticks in the Register, 30 from the Roll, 20 with eight players. `GraveSet` reads the court's own
  lids and digs nothing there; called by an egg anywhere else it still digs pits and lids them.
- **The Sexton's Register** is found in Ice and Fire's mausoleum chests (one in four) and laid open on the
  **lectern** (`SextonsLecternBlock`, `Sepulchre.call`). The book stays there through a reset; a kill spends it.
- **Wraiths are entities** (`DreadWraithEntity`): one per lid in the Roll Call, 1% each on reaching him, drawn back
  in by its lid.
- **Drops:** the Register, shut (core), 3 to 6 Gravewax, the Sexton's Hood, 9 to 18 topaz beads, and Interred in Dissonant
  (`loot_table/entities/dread_lich.json`, `boss_shares`, a bestiary page). **Hush** and **Interred** are built in
  Exile Tinkers; Gravewax is a Tinkers material (head and binding, tier 4, #3455) and its part sprites wait on the
  part-sprite generator.
- **His own sound events** (`entity.dread_lich.*`, twenty, vanilla stand-ins), each lid creaking at its own pitch.
- He re-forms beside a grave's mouth and is lifted out of a pit, so an open grave never holds him.
- A third GameTest, `pushedLidSlidesShut`.

Stand-ins: the lid, lectern and item textures are vanilla's, the wraith is cold wisps, and the floor is deepslate tile
(dread stone is Ice and Fire's). The Hollow counter keeps its provisional reading until Ian rules on it.

## Open questions

1. **Replace the mod's Lich, or keep it as a wandering mini-boss beside this one?** Default: replace (as Anu).
2. **Do the nine graves also feed Dread Land loot?** Default: no; the register is the only key.
