# The Lich Lord, Unmourned King

**Rung / act / level band:** Act 6 side boss, in the Welkin over the Hardlands (not a ladder gate, so it stays off the
Reckoning Board). Levels 450 to 550, fought at level 520: above the Dread Lich and the Dread Queen, whom he outranks.
**Fight:** 5 minutes, 3 phases (Dissonant adds a fourth). **Status:** new (2026-12-17). Ian: "a dark, ominous floating
fortress where the Lich Lord and his vampire lieutenants reign". **His fight is built in code (2026-12-17) on a
stand-in body, and has not been played**: see [What is built](#what-is-built). His house, the
[Fortress of Solitude](../places/fortress-of-solitude.md), stands in code with his three lieutenants in it.
**Signature verb:** never stand alone. He is the lord of solitude, and every blow he owns is aimed at whoever has
nobody beside them. A player in company takes half; a player alone takes it whole and feeds him.

**Lever (a condition, #1130):** a player is *Kept* while a creature that is on their side stands within 5 blocks:
another player, a companion, a tamed beast, a Goety servant, a Command squad member, a clay soldier, a townsperson, or
one of the court's freed prisoners (below). The fight never asks which. A player with none of these within 5 blocks
is *Alone*.

## Who he is

The Blood Courts trace their blood to the Mother and their law to him. He was the first of their lords and he
outlived his own thirst: a vampire who would not feed, who starved until the body was done and only the will was
left, and who found that the will was enough. The Courts crowned what remained. He raised his keep off the ground so
that nothing living could come to him unasked, and three of the Courts' barons keep his doors: the Confessor, the
Cupbearer and the Castellan. What leaks from the phylactery in his belfry is the malignance, and it has reached the
islands round him. Ledger margin: "He took the island up so no one could come. Go together."

## Summon and arena

- **Where.** The Fortress of Solitude, one per world, in the Welkin over the Hardlands ring. `/locate structure
  exile_wilderness:fortress_of_solitude`; the tainted islands round it and the blue fire in its belfry point at it.
- **The call.** A lieutenant's **Signet** (each drops his own; loot, never crafted) pressed into the arm of the
  throne in the sanctum. One signet calls him. The belfry's fire goes white, the phylactery tolls like a bell with no
  clapper, and he stands up out of the throne over 100 ticks.
- **A soft gate, not a lock.** Every lieutenant still alive answers the call in phase 2 as an add with his own trick
  (below). A group that has cleared all three halls fights him alone, which is the fight as tuned.
- **The court.** He does not fight in his house. The call raises **the Pale Court** (`BossArena`): a disc of pale
  tile 44 blocks across, level with the sanctum, north of the keep, joined to the sanctum's north wall by a bridge of
  ribs. Six rib pillars (2x2, 5 high) are the cover. Three gibbets hang at its rim, a prisoner in each.
- **Arena rule and anti-cheese.**
  - *Leash:* he never leaves the court; carried out, he is back on its middle at once, healing 1% a second.
  - *The edge:* a player who falls or glides off is **Recalled**: set back on the rim at a quarter less health, once
    every 10 seconds, so the drop is neither a death nor an escape.
  - *Height and blocks:* placed blocks crumble to bone dust 400 ticks after placement (`FightBlocks`); a pillar over
    4 blocks is struck by Pale Lance until it falls. The tile is protected.
  - *Creativity is allowed:* anything on your side keeps you company (the lever), and a bridge you build to a
    banished friend is a bridge.
- **Reset.** No player on the court for 300 ticks: the court sinks, he sits, the prisoners are back in their
  gibbets, and the signet lies on the throne's arm (a kill spends it).
- **Hollow** closes the rib bridge and Recall has no cooldown.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** **At rest** he sits the throne with his
chin on his hand, and the sanctum's lanterns lean away from him. **In the fight** frost-pale ash falls where he has
stood, and a lone player's breath shows.

## Model

**Silhouette in one line:** a seven-block king of bone seated in the air, a fur mantle gone to cobweb over a cuirass
of black glass, a tall crown of iron thorns grown into the skull, no jaw, one long hand always held out palm up as if
for a cup that is not brought.

- **Size:** 7 blocks to the crown's points; he floats a block off the floor. GeckoLib 4.9.5, rigged with
  `geo_rig.py`: the mantle and the long hands want many bones and blended chains.
- **Part tree:** `root` > `pelvis` > `spine` > `cuirass`, `mantle` (four tiers) ; `neck` > `skull` > `crown`;
  `arm_l` > `forearm_l` > `hand_l` (the asking hand, `glove.py` fingers); `arm_r` > `forearm_r` > `hand_r` >
  `sceptre`; `phylactery` (a caged heart of dark crystal hung at the breast on a chain).
- **Texture:** one 1024² sheet. Ramps: `court_bone` (ivory to grey), `black_glass` (the cuirass, violet highlights),
  `cobweb_fur`, `thorn_iron`.
- **Glow layer:** the eye sockets, the phylactery, the thread of Pale Lance.
- **Parts** (`PartedBoss`): the `cuirass` is a ×0.3 plate that cracks off in phase 2 and bares the `phylactery`
  (×1.5). The `crown` is a part with health: broken, Banish takes twice as long to wind up. The `hand_l` breaks to a
  stump in phase 3, which ends Grasp (Limbs).
- **Damage reads from afar:** the mantle tears tier by tier, the cuirass cracks, the phylactery dims.

## Animations

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| `rise` | summon scene | 100 | he stands out of the throne, the mantle falling open |
| `idle` | loop | 80 | drifts, the asking hand opening and closing |
| `lance_windup` | event 110 | 22 | the sceptre levels; a thread of light joins him to the one most alone |
| `sunder` | event 111 | 30 | the sceptre draws a line across the floor |
| `grasp` | event 112 | 26 | the asking hand turns over and presses down |
| `banish` | event 113 | 40 | he points; a crimson thread, then a back-handed dismissal |
| `long_night` | event 114 | 60 | both arms close the mantle over himself |
| `solitude` | event 115 | 100 | he kneels and the court goes out |
| `bereft` | event 116 | 120 | he reels, the hand out to nobody |
| `death` | event 117 | 120 | the crown falls first; he looks for it and comes apart |

Bespoke particles: `lich_lord:pale_ash`, `lich_lord:thread`, `lich_lord:rib_dust`. Own projectile:
`lich_lord:pale_lance`. No vanilla stand-ins.

## Attacks

Damage is a share of an on-band player's health; every tell holds at least the Act 6 minimum. A Kept player takes
half of every figure. **The tension:** company is safety, and his attacks pull company apart.

### Phase 1, the Audience (100 to 65%)

- **Pale Lance:** a bolt at the player most alone, 22-tick tell (the thread shows who), 16%. Step beside someone
  and the thread breaks: it re-aims once, then fires at where its target stood.
- **Sunder:** a wall of ribs rises along a drawn line across the court, 30-tick tell, 10% to anyone on the line,
  and it stands 8 seconds. It splits the group. Three blows break a rib, or walk round its end.
- **Grasp of the Unmourned:** hands come up in three marked circles under the players most alone, 26-tick tell,
  root 2 seconds and 12%. Step out; a Kept player is let go at once.
- **Heed:** he heals 0.5% a second for each player Alone, shown as ash streaming from them to him.

### Phase 2, the Exile (65 to 30%)

The cuirass cracks off; the phylactery is bare.
- **Banish:** he marks one player (crimson thread, 40 ticks) and throws them to an oubliette islet 20 blocks off
  the rim, 8%. While anyone is banished he is **Unanswered**: he takes half. A rib bridge grows back to them in 10
  seconds; a glide, a grapple or a block bridge is faster, and going to fetch them ends it at once.
- **The lieutenants.** Each one left alive arrives now: the **Confessor** kneels at the rim and heals him while he
  kneels (strike him off his knees), the **Cupbearer** drinks from a chalice that fills when a player is hit while
  Alone and passes it to him (spill it: any blow while he carries), the **Castellan** drops a cage of bars round the
  largest clump of players (three blows on a bar, or stand apart by a step so no clump is largest).
- **Long Night:** the court goes dark for 6 seconds, 60-tick tell; players see only who is within 5 blocks of them.
  Pale Lance fires twice in it.

### Phase 3, the Solitude (30 to 0%)

The asking hand breaks to a stump (if it hasn't): Grasp is gone. **The Solitude** (set piece) at 30%, then Banish
marks two.

### Dissonant (fourth phase)

**No Company But Mine:** at 15% every servant, beast and soldier on the court turns its back for 8 seconds and
counts for nothing; only players and prisoners keep you.

**Hollow counter:** a group that fights in one tight knot teaches him **Mass Grave**: a marked circle under any
three players within 2 blocks of each other, 30-tick tell, 20%. Company is within 5 blocks, not on one tile. The
change is shown, never silent.

## The memorable moment

**The Solitude.** At 30% he kneels and the court goes out. Each player is alone in the dark: they see themselves,
the floor under their feet, and the others only as small far lights that are not where they were. For 12 seconds no
attack falls. Walk to a light. When two players touch, their dark breaks for both and they see the court again; when
everyone has been found, or the 12 seconds end, the dark lifts. Each player found leaves him **Bereft** for 40 ticks
more (stunned, ×2, up to 160), and each player still alone at the end takes 30% and heals him 5%. A player who came
alone walks to a prisoner's light instead. Built as a client fog and a per-player light entity from synced data; the
lights' places are the true places turned by a fixed angle per player, so finding is fair and teachable.

## Difficulty and fairness

A first attempt dies to drift: the group spreads to dodge Sunder, Lance finds whoever drifted, and Heed gives the
health back. Mastery is moving as pairs, breaking a rib rather than walking round it alone, and fetching a banished
friend in 3 seconds. Every death reads as "I was by myself": the thread, the ash and the breath all show it first.
The hardest combination is Banish under Long Night; the way out is that the banished player's islet keeps its own
light.

## Adds

The three prisoners in the gibbets (people of the Hardlands; Peoples names). Break a gibbet's lock (three blows) and
its prisoner follows the nearest player for 40 seconds and keeps them company, then runs for the bridge. They cannot
be hurt by players. The lieutenants, when alive (above). No other adds.

## Resonance modes

Dissonant: the fourth phase above, and one **Forsaken** modifier drop (armour: while nobody on your side is within 8
blocks, 10% of what you take is put off for 3 seconds and halved if company arrives in time). Hollow: Mass Grave.

## Drops

- **Core:** the **Unmourned Crown** (bestiary page and the Recurrence; every fighter at the first kill, boss shares).
- **Material:** 3 to 6 **Kithbone**. Role, **Kinship**: armour of it is a tenth harder for each creature on your
  side within 8 blocks, up to three. Nothing else pays the wearer for company (Dreadvelvet's Heraldry pays a team's
  focus on a foe).
- **Trophy:** the **Empty Cup**, wall decor.
- 1,200 to 2,400 coins as beads in his own table; Apotheosis gems by the Act 6 table.
- **Each lieutenant** drops his **Signet** (the call, and a trophy) and what a Vampirism baron drops.
- **The malignance** does not lift when he dies. See Open questions.

## Finisher

**Forgotten** ([finishers.md](finishers.md)): a cage of ribs closes on a spent player and they fade from the feet up
while the others watch. Death: "was forgotten by". His verb frees them: anyone on their side stepping within 2
blocks of the cage.

## Sound

`lich_lord.rise` (a bell with no clapper), `lich_lord.thread` (a held glass note that rises as the Lance winds),
`lich_lord.sunder` (ribs through tile), `lich_lord.banish` (a door shut far away), `lich_lord.solitude` (every sound
but your own steps stops), `lich_lord.found` (two voices breathing in), `lich_lord.bereft`, `lich_lord.death`.

## Build plan

- `mods/exile-frontier/.../boss/lichlord/`: `LichLordEntity` (a `FrontierBoss`), `LichLordAttacks`, `Company` (the
  lever: who is Kept, as a shared primitive other fights can ask), `PaleLance`, `RibWall`, `PaleCourt` (on
  `BossArena`), `GibbetBlock` and the prisoner, `Solitude` (server state) and `client/SolitudeFog`,
  `LichLordFinisher`, `LichLordRegistry` (signets, crown, Kithbone, cup).
- The lieutenants: `boss/lichlord/Lieutenant` layers on Vampirism's baron as `MotherFight` layers on the Mother, by
  the title the fortress gave him.
- Wilderness: the throne becomes a block that takes a signet (`FortressOfSolitude.furnish`), and the Pale Court's
  site north of the keep is kept clear.
- Exile Tinkers: Kithbone and Kinship, Forsaken.
- Data: damage types `lich_lord_lance`, `lich_lord_sunder`, `lich_lord_grasp`, `lich_lord_forgotten`; scenes
  `lich_lord_reveal`, `lich_lord_fall`; bestiary page; loot; `boss_shares`.
- GameTests: Kept and Alone by every lens; Lance re-aims once; Unanswered ends when the banished are fetched; the
  Solitude's lights are the true places turned; a lieutenant alive arrives and a dead one does not.

## What is built

Built 2026-12-17 in `mods/exile-frontier/.../boss/lichlord/`, and not yet played by anyone:

| Piece | In code | Differs from the plan above |
|---|---|---|
| The lever | `Company`: Kept is another player, a freed prisoner, an owned creature, a townsperson, a team mate or anything in the entity tag `exile_frontier:company`, within 5 blocks | Goety servants, Command squads and clay soldiers count only if they are owned, teamed or named in the tag; nothing names them yet |
| Summon | `LichThroneBlock` (the fortress seats it in the sanctum): a Signet in its arm raises the Pale Court and calls him. A kill spends the Signet; a wipe sinks the court and keeps the Signet, and a bare hand calls him again | The court is level with the belfry (y + 8), 39 blocks behind the throne, joined to the belfry's arch by a rib bridge: a bridge from the sanctum would have met the gaol's roof |
| The Pale Court | `PaleCourt`: a 22-block disc of its own blocks, six pillars, three gibbets, the oubliette islet 42 blocks off. Laid only in air and removed only where it is its own blocks, so it cannot eat the fortress | No crumbling floor in Hollow yet |
| Halving and Heed | Every blow of his is halved on a Kept player; each Alone player heals him 0.5% a second, with ash streaming from them to him | As planned |
| Pale Lance | A thread from the sceptre to the most-alone player for 22 ticks, re-aimed once if they become Kept, then a beam down the line, 16% | A beam, not a projectile of his own |
| Sunder | A marked line across the floor (30 ticks), 10%, then a rib wall 3 high for 8 seconds; a rib breaks in a few blows | As planned |
| Grasp | Circles under the three most-alone players (26 ticks), 12% and a 2-second hold unless Kept. Ends when his asking hand breaks | As planned |
| Banish | Phase two on: a crimson thread (40 ticks, 80 with the crown broken), 8%, then the oubliette. He takes half until they are back, dead or fetched; the islet's bridge grows over 10 seconds. Two marks in phase three, never the whole group | As planned |
| Long Night | Phase two on: a closing ring (60 ticks), then six seconds of dark with two Lances | Vanilla's Darkness effect, not a look of his own |
| The Solitude | Once at 30%: 12 seconds in which nobody can be hurt. Players are blinded and each other, and the freed prisoners, glow through it; the gibbets open. Whoever comes within 2 blocks of another is found: 2 seconds of Bereft each (to 8), in which he takes double. Whoever is still alone at the end takes 30% and heals him 5% | Vanilla Blindness and Glowing stand in for the fog and the far lights; the lights are true places, not turned |
| Dissonant, Hollow | Fourth phase at 15%: No Company But Mine (8 seconds in which only players and prisoners keep you). Hollow: he learns Mass Grave from a group fighting on one tile and says so; no Recall | As planned |
| Recall | Fall off the court and you are set back on its rim at a quarter of your health; a second fall within 10 seconds is a real fall | As planned |
| Lieutenants | `Lieutenant` lays one move over each titled baron, and each always drops his Signet. Those alive within 96 blocks come to the court at 65% | A layer over Vampirism's baron (as `MotherFight` over the Mother), not entities of their own |
| Finisher | Forgotten (`LichLordFinisher`): broken by anyone on the held player's side stepping within 2 blocks | The shared finisher's clips; none of his own |
| Drops | The Unmourned Crown (core, boss shares), 3 to 6 Kithbone, the Empty Cup, 1,200 to 2,400 coins, the Unmourned Ash dye | Forsaken (Dissonant) and Kithbone's smithing in Exile Tinkers are owed |

**Art and sound owed** (every one a stand-in today, by the pack's convention of borrowing a finished creature until
the new one's art exists):

- His model, skin, crack and stump art and clips: he is drawn as the Dread Lich at 1.4 scale and plays its clips.
- His particles (bone dust, cold wisp and grave fire are the Dread Lich's; crimson is plain dust) and his sounds
  (all the Dread Lich's).
- The prisoner: a plain humanoid in the default skin until the folk renderer dresses them.
- Blocks and items: the throne (blackstone stairs), Pale Tile (calcite), Court Rib and Rib Wall (bone block), the
  gibbet (iron bars, a spawner cage while it holds someone), the Signets, crown, cup and Kithbone (vanilla icons).
- The lieutenants' tells are vanilla dust and bell sounds.
- His reveal scene is the Dread Lich's cut scaled up; no fall scene; painting and disc wait on #1484.

## Open questions

1. **Does the malignance lift when he dies?** As built it is decided at world generation and never changes. Options:
   it stays (the land remembers); or his death starts a slow cleansing of the tainted islands, which needs a
   runtime pass over them.
2. **One signet or three?** As planned one calls him and the living lieutenants join the fight (a soft gate).
   Option: all three are needed (a hard gate, against the soft-gates rule).
3. **Solo.** As planned a lone player needs a companion of some kind or the prisoners. Option: solo players are
   always counted Kept at half strength.
