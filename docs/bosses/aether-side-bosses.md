# The Aether's side bosses: plans (#635)

Seven fights came in with The Aether 1.5.10 and Integrated Aether 1.0.2 (Acts 5 to 7; family notes
[aether.md](../progression/families/aether.md), proposal and verdicts
[2026-11-29-the-aether.md](../inspiration/2026-11-29-the-aether.md)). Ian took them as side bosses with "plans later".
This file is that plan pass: one plan per fight to the bar in [BRIEF.md](BRIEF.md), checked against the collisions in
[README.md](README.md). Each plan ends with a verdict line: (a) keep the mod's fight and change only data, (b) a
side-boss rework through a mixin or a subclass of the mod's entity, or (c) promote it to a rung as a new Exile Frontier
fight. Each recommends one. Ian decides.

Written 2026-11-29 from the shipped jars (read only: lang, loot, structures, entity data, `javap -p` signatures).
Planning only: no code, data or other docs change with this file.

## What the jars say

Facts every plan below rests on. Where a fact differs from what the pack's notes say, the last column says so.

| Fight | What the jar does | Arena (Integrated Aether's pieces) | Differs from our notes |
| --- | --- | --- | --- |
| **Slider** | `PathfinderMob`, 400 health, no gravity. Asleep until hit. Moves only along the six axis directions toward its target (`SliderMoveGoal`, `SetPathUpOrDownGoal`), up to 2.5 blocks a tick, breaks blocks in its way (`CrushGoal`) except `#aether:slider_unbreakable`. Below a quarter health it is "critical": red, faster, shorter pauses. | `bronze_dungeon_arena`: a hall about 21 by 23 blocks, 11 high, four pillar clusters, locked carved stone throughout (unlocked by its death). | The damage gate is wider than the tag. A hit counts if the held item can do NeoForge's `pickaxe_dig` action, **or** is in `aether:slider_damaging_items` (which still holds `#minecraft:pickaxes`), **or** is the correct tool for carved stone; also Quark's pickarang. The attacker must be inside the room. So the four Tinkers entries we added are a backstop, and `tconstruct:vein_hammer` is moot (the gear family cut it). |
| **Valkyrie Queen** | `AbstractValkyrie`, 500 health, 13.5 attack. Dialogue screen; she counts 10 Victory Medals in the inventory and takes them. Lunges (`LungeGoal`), teleports around her target (`ValkyrieTeleportGoal`, also to get unstuck), throws a homing thunder crystal every 450 ticks within 28 blocks. Targets whoever did the most damage. Flies; breaks blocks. | `silver_dungeon_arena`: a hall about 35 by 34, 19 high, five pillar pairs down each long wall, shallow water channels. | None. Medals also come from the Keepers (below). |
| **Sun Spirit** | 500 health, flies a box around the room. **Immune to every hit except while frozen.** It freezes for 175 ticks only when struck by an ice crystal whose source is a living thing (one a player batted back); `#aether:is_cold` holds only that damage type. Every freeze spawns a Fire Minion. Every fifth crystal is ice; it drops fire under itself every 35 ticks; touching it is 10 damage and 8 s of fire. | `gold_dungeon_arena`: a hall about 37 by 36, 16 high, lava channels in the floor; two Fire Minion spawners in the forge before it. | "Fire and ice crystals you bat back": only the ice crystal matters. Fire crystals are just a dodge. |
| **The four Hands (the jar's Keepers)** | **There are no Keeper classes.** Integrated Aether has 7 classes; its only Keeper code stops Keepers hurting or targeting each other (`IntegratedAetherKeepers`, by the scoreboard tag `integrated_aether.keeper_of_*`). The Keepers are tagged mobs from four trial spawners: **Tides** a `minecraft:bogged` (140 health, scale 1.5, Power IV Punch bow, Neptune armour), **Suns** a `minecraft:blaze` (140, 1.6), **Winds** a `minecraft:breeze` (140, 1.6), **the Meridian** an `aether:valkyrie` (320, 1.4, armour 14, toughness 6). Their attacks are vanilla's and the Aether's own AI. | All four on **one** summit piece (`meridian_observatory_summit_5`): a domed hall about 27 by 27 of open floor, about 35 high to a quicksoil-glass crown, each spawner boxed by four iron doors. Three Create depots with content observers are the "roof stands"; redstone links open all four cells together. | Our notes say each Keeper guards a vault wing and the Hours open wing vaults. In the jar the **wings hold the Hours** (flooded west room: Tides; east wing targets: Winds; sun forge, play a disc: Suns) and the summit lectern says "With all three in place, the four Keepers wake." So all four wake at once; the Act 6 and Act 7 split cannot hold without editing the summit's redstone. The Meridian "stays calm until hit". Keeper rewards are trial-spawner ejects (1-2 Victory Medals each; the Meridian Key for her), and her key opens the two summit vaults once per player. |

Also true, and handled below: the Aether's three bosses each set 50 vanilla XP (Exile Core's `VanillaXpRemoval`
already strips it); the bronze reward chest still pays `minecraft:arrow`, which the gear family cut (drop it); the
Hand of Tides shows cut gear (Neptune armour, a vanilla bow) with drop chance 0.

## Shared rules for all seven

So each plan only says what is its own.

- **Damage** is a share of an on-band player's health at the fight's level, a table value, so armour still counts. No
  single hit is above 35%. **Grace:** 20 ticks after any damaging hit in which no attack damages that player; 40 after
  a knockdown or a fall. **Spacing** (AttackDirector): at most two tells in flight, landings on one player at least 15
  ticks apart, and the same tell always means the same attack on the same count.
- **Arena.** The Aether's dungeons already run Nitrogen's `BossRoomTracker`: the doorways seal when the fight starts,
  only players inside the room interior count, and the boss resets at full health when every player has left or died.
  That is the leash. On top: damage from outside the room is refused (the Slider already does this); blocks placed
  during a fight crack over 40 ticks and drop as items (FightBlocks); locked dungeon stone cannot be dug. Hollow keeps
  the doorways shut until the fight ends. The observatory summit has no tracker, so the Keepers get BossArena's own
  leash (below).
- **Aether rules in play.** Torches go out in the Aether; ambrosium torches burn. Zanite tools **Cling** (stop a fall on
  any wall), gravitite tools **Uplift** (a full hit throws the target about three blocks up, less by knockback
  resistance). Fights use both where they help and never require them; each fight says its fallback.
- **Scaling.** Health ×(1 + 0.75 × (players − 1)) on top of Exile Core's level scaling. Base health starts at the jar's
  value and is tuned at the #632 boot toward the BRIEF's lengths (Acts 5-7: 3 to 5 minutes, 2 phases, a third in
  Dissonant). Each plan lists what changes for one and for eight.
- **Resonance.** Standard is the fight as written. Dissonant adds a third phase at 25% and one Dissonant-only Tinkers
  modifier drop. Hollow learns one named counter.
- **Models.** The Aether's three bosses keep the Aether's own box models (players must know them; the assets are
  referenced by resource location, never copied). We add parts in a render layer of our own (`HierarchicalModel`,
  1/16 texels, Box UV) with Resonance blue-white glow. The Keepers become our own entities over vanilla rigs, as the
  Warden plan does.
- **Animations** for our additions come from the server: synced `STATE` plus entity events from 70 up (Frontier's
  `Keys`). The Aether's own animations stay as they are.
- **Code homes.** Reworks of the Aether's entities are mixins in Exile Compat (`exile/compat/aether/`, beside #639's
  snuffed twins), pinned to Aether 1.5.10. Each mixin only forwards to a plain state class, so the logic is ours and
  testable. New Keeper entities live in Exile Frontier (`boss/aether/`) and use FrontierBoss. Both routes use the
  README's primitives (Telegraph and GroundMarks, AttackDirector, FightBlocks, HollowCounter).
- **Drops** keep each dungeon's key and reward chest (zanite at Act 5, enchanted gravitite at 6, ambrosium blocks at
  7, plus sapphire beads). Each fight adds one Apotheosis gem per player (epic below level 55, mythic from 55) and a
  Dissonant modifier. No new Tinkers materials: the act's materials already have their roles.
  **Gems landed (#739):** the three dungeon bosses roll `exile_core:boss_shares/aether_gem_{normal,flawless}` per
  player through Exile Core's boss shares (`data/aether/exile/boss_shares/`); the Keepers' eject tables carry the gem
  and 3-5 diamond beads. Purities and the shared Keeper table: DESIGN-CALLS bosses 10.

## Verb check

Each verb against the README ladder (and against the side bosses the pack already runs, where they come close).

| Fight | Signature verb | Nearest existing verb | Verdict |
| --- | --- | --- | --- |
| Slider | Mine it on the move: only picks bite, and only on the seam that trails its slide | Mossback (lead its roll into a pier), Drill Abbot (dig in), Mowzie's Wroughtnaut (hit its back) | Distinct. The Slider is never lured into anything (no crash-into-pillar payoff, which is the Mossback's). The seam moves with every slide, so it is a chase, not a fixed back. |
| Valkyrie Queen | Parry her lunge: block on her flash and she is thrown off balance | Warden (pass the noise) | Distinct. Nobody on the ladder parries. She challenges each player in turn by a shown rotation, not by who is loudest or hit hardest, so the group never hands her attention around (that would be the Warden's). |
| Sun Spirit | Rally the cold: keep the ice crystal in the air from player to player until it is cold enough, then drive it in | Prism Choir (return the song), Foundry Keeper (quench), Twilight's Lich (hit its bolts back) | Near, fixed. A single return is the Lich's and the Choir's ending. Here the verb is the **pass**: one strike does nothing, three touches between players do. Cooling the boss to open it rhymes with the Keeper's quench, but the Keeper is lured under water; nothing is lured here. |
| Hand of Winds | Ride its blast: step into its updraft charge to be thrown up to the perch it hides on | Gale Orrery (find the lee), Arc Tyrant (spires), Tolling Ring (off the ground on the beat) | Distinct. The Orrery teaches sheltering from wind; this teaches using it. The Orrery's Updraft modifier is not reused (its drop is Crosswind). |
| Hand of Tides | Strand it: it can't be hurt while it stands in water, so lift it, shove it or catch the ebb | Foundry Keeper (quench: lure it under a sluice), Ooze Regent (go inside) | Near, kept. The mirror of the quench (take it out of water, not put it in), and the means differ: Uplift, knockback or the tide clock, never a lure. Diving is only a dodge here, never the way in. |
| Hand of Suns | Look away when it flares: its glare burns whoever is facing it | Warden (blind), Gale Orrery (lee) | Distinct. Walls do not stop the glare, so it is never a cover check. Only facing matters. |
| Hand of the Meridian | Keep a light on her: in the dome's false night she can be struck only inside ambrosium light, and she snuffs any light that stands still | Hollow Star (carry the stars home) | Distinct. No delivery: the light is held on her, not carried somewhere. Nothing else on the ladder fights in the dark (the Warden plan chose not to). |

Attacks were checked the same way: no lane-roll into a pier (Mossback), no twelve-stroke count (the Ring's Last Hour),
no time lock (Escapement), no lee check (Orrery). Two theme notes, not verb collisions: the Keepers' "stopped clock"
sits close to the Escapement's clock (Q under the Keepers), and the four Keepers share a word with the Foundry Keeper
(rename, below). The Meridian's stands are left as they are in the jar and never worked mid-fight, so the README's
"six arena devices, a seventh is one too many" holds.

---

## The Slider

**Side boss beside rung 5 / Act 5 / level band 36-45 (the Slider is level 40).** **Fight:** 3 to 4 minutes, 2 phases
(a third in Dissonant). **Status:** first slice built, uncompiled and not booted (#732): the seam rule owning the
damage check (pick on the trailing seam bites and cracks; anything else, from above or from outside the room clangs,
no chat line), the arrival, every slide on a 20-tick lane tell with the jar's pauses lengthened, cracks and the flinch,
and the Compactor (`exile-compat` `aether.SliderFight` / `SliderWalls` / `SliderCues`, a mixin on the jar's `Slider`;
the schedule is Exile Core's `Compactor` rule, with its test). Not yet built: Double-back, Grind, Tremor, the ceiling
phase (transition, Drop, Settle, Ceiling run, Cross-slide), the ceiling coming down 3 with the walls and the tracker's
interior shrinking, damage as shares of health (the jar's collide hit still runs), the model layer and animations, our
own sounds (vanilla stand-ins now), Dissonant, Hollow, drops, scaling and the GameTests.
**Signature verb:** mine it on the move. It is a living block: only picks bite, and only on the seam that trails its
slide, so you hit it from behind while it goes.

### Who it is

The bronze halls were a quarry before they were a tomb. The sky-masons came to one stone they could not cut: when the
first pick went in, the stone moved. They walled it in and wrote over the door that it would only ever go in straight
lines. It still slides the hall on the floor's grid, and the seam where that first pick went in still opens when it
moves.

### Summon and arena

- **Where.** Integrated Aether's `bronze_dungeon_arena`: about 21 by 23 blocks of floor, 11 high, four pillar clusters
  (two at each end) and the treasure door in the north wall. All of it is locked carved stone.
- **Call (jar, kept).** It sleeps until a player inside the room strikes it with a mining tool. New: 60 ticks of
  arrival in which it can't be hurt. The doorways seal (jar), it lifts half a block with a grinding drone, its runes
  light and its seam shows for the first time. Then the boss bar.
- **Arena rule.** The room. Hits from outside it are refused (jar: "too far"). The room resets when empty (jar).
- **Pillaring.** It breaks any placed block in its path (jar `CrushGoal`), and placed blocks crack anyway. Standing on a
  pillar cluster works in phase 1 only: from phase 2 it slides on the ceiling and drops.
- **Ranged.** Only mining tools hurt it; that is the verb. Bows, spells and thrown weapons clang off (an Exile Core
  `Cue` and a spark, which replaces the jar's chat line "Hmm. Perhaps I need to attack it with a Pickaxe?").
- **Wrong face.** A pick on any face but the seam clangs too: no damage, a bright chisel ring, so a player learns the
  rule from one swing.

### Model

**Silhouette:** the Aether's carved-stone cube (about 3 blocks; the entity table gives it 3.0 by 3.0, read by order,
so check it at the boot), with a lit seam down one face. We keep the Aether's model, texture and its red critical
look. Our layer (`SliderSeamLayer`) adds:

| Part | Box (px) | Notes |
| --- | --- | --- |
| `seam_n`, `seam_e`, `seam_s`, `seam_w` | 2 × 40 × 1, centred on each side face, 0.5 px proud | **glow**; only the face in `SEAM_FACE` is drawn |
| `crack_<face>` | 48 × 48 × 0 plane on each side face, 0.25 px proud | 4 crack stages from a 64 × 64 sheet; one stage per face in `FACE_CRACK` |
| `grit` | none | particles, not boxes |

Texture `slider_seam.png` 64 × 64 (seam and cracks) with `_glow`. Single entity: one cube.

### Animations

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| wind_up | event 70 | 20 | rocks 4° back onto its trailing edge; the seam on that face lights |
| slam | event 71 | 8 | stops dead against a wall, a 1 px shudder |
| grind | event 72 | 25 + 10 | lifts 8 px, turns 90° in 10 ticks |
| climb / drop | synced `STATE` | 30 / 6 | rises to the ceiling; drops straight down |
| flinch | event 73 | 30 | a face cracks through: it judders and sinks 2 px |
| compactor | event 74 | 60 | goes red (the jar's critical) and hums down an octave |

### Attacks

**The seam rule.** During a slide's wind-up and the slide itself, the seam is on the **trailing** face (the one
pointing away from where it is going). For 20 ticks after it stops, the seam stays on that face. A pick strike on the
seam deals full damage and adds a crack. Four cracks on a face make it **flinch**: 30 ticks of stillness in which any
face takes damage at ×1.5. Then that face resets.

#### Phase 1 (100% to 50%, about 100 s)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Slide (every 50-70 ticks) | 20 ticks: it rocks back, grinding rises in pitch, a 3-wide dust lane runs from its front face to the wall along one axis | slides the lane at up to 2.5 blocks a tick and slams the wall | step sideways off the lane, then chase it and pick the trailing seam | 30%, thrown out of the lane |
| Wall slam (every Slide's end) | the Slide itself; dust bursts on the wall where it will hit | a 2-block shock along that wall | don't wait against the wall it is heading for | 10% |
| Double-back (from 75%; 15 ticks after a Slide ends) | 15 ticks: the seam jumps to the opposite face, a doubled grind, the same lane redrawn back | slides back the way it came | the chaser behind it is now in front: step aside before the lane fills | 30% |
| Grind (two or more players touching it for 30 ticks; at most every 240) | 25 ticks: it lifts, grit sprays from all four faces, a millstone groan | turns 90° in place; hits everyone within 1.5 blocks of a face | back off 2 blocks; find the seam again after the turn | 20%, pushed 3 blocks |
| Tremor (every 300) | 30 ticks: dust falls from 4 to 6 ceiling spots, shown as 2-block rings, a low rumble | carved-stone chunks land on the rings | leave your ring; rings are never drawn on a live lane | 20% each |

**Transition (at 50%): it goes up, 80 ticks, can't be hurt.** It slides to the hall's centre, rises to the ceiling and
hangs there; dust pours from its edges. The pillar clusters crack (cosmetic). Phase 2's first tell starts as the bar
unlocks.

#### Phase 2 (50% to 0, or to 25% in Dissonant, about 110 s)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Drop (every 160) | 30 ticks: its 3 × 3 shadow sharpens on the floor under it, stone creaks, dust falls in a column | drops straight down; a 1-block shock ring | leave the shadow | 30% (ring 10%) |
| Settle (after every Drop) | it sits for 40 ticks; the **next** lane is already drawn and the seam lit on the face away from it | the melee window | hit the seam, and step off the drawn lane before it goes | none |
| Ceiling run (every 240) | 30 ticks: grit streams along a ceiling lane; its shadow lane shows on the floor, ending in a marked 3 × 3 | slides along the ceiling and drops at the lane's end | keep out of the end square | 30% |
| Slide and Double-back | as phase 1 | as phase 1 | as phase 1 | 30% |
| Cross-slide (from 35%) | 30 ticks: two lanes in an L, both drawn before it moves | slides one, then the other | stand outside both lanes; the L's inside corner is safe | 30% |

Grind and Tremor leave in phase 2; the ceiling is busy.

### The memorable moment

**The Compactor (at 25%, the jar's critical).** It turns red and hums down an octave, and the room starts to close.
Every 100 ticks one wall moves in by one block: 40 ticks of tell first (dust along the wall's foot, its mortar lines
lighting, a deep grinding), then the whole wall slides. The pillar clusters are swallowed. The room stops at 11 by 13,
and the ceiling has come down 3 blocks with it. In the small room its lanes are short, so dodges are tighter, but the
chase is short too: a group that has learned the seam gets a hit in on every slide. A player caught by a moving wall
is pushed ahead of it, never crushed. Pinned between a wall and the Slider, they take 20% and pop up on top of it.

Built from FightBlocks: each wall ring is a scheduled block swap of locked carved stone, saved across reloads and
restored on death or reset. The tracker's room interior shrinks with it.

### Difficulty and fairness

- **First attempt:** lost in phase 2. Chasers stand in the Double-back lane; the group stacks in a Cross-slide's L; the
  Compactor pins someone against the wall.
- **Mastery:** chasers wait on the axis line behind it, not beside it, and read the seam's face before the lane. A
  skilled group gets two or three seam hits per slide and flinches it twice a phase, about 3 minutes instead of 4 to 5.
- **Why deaths read as mistakes:** every slide shows its lane 15 to 30 ticks ahead; it only ever moves along a lane it
  has drawn; walls are shown 40 ticks before they move; no wall kills.
- **Hardest combination:** a Cross-slide during the Compactor while a wall's tell runs. **Way out:** the L's inside
  corner. The spacer never lets a wall move within 15 ticks of a slide's landing, and never draws a lane into the
  moving wall's band.

### Adds

None. The room is the add.

### Resonance modes

- **Dissonant, phase 3 (25% to 0):** the Compactor runs faster (every 60 ticks) and stops at 9 by 11. Two new attacks:
  **Spall** (each slide also shoots a 1-wide carved-stone tile ahead of it along the lane, shown as a thin second lane
  inside the first, 20 ticks) and **Rebound** (it bounces off the wall back along the lane without the 15-tick pause;
  tell: the grind sounds twice during the wind-up). **Drop:** the Dissonant modifier **Unlock** (pickaxe or hammer):
  mines the Aether's locked dungeon stone outside a live boss room, for building with and for shortcuts.
- **Hollow:** **"chase it from the same side and it turns on you."** If the same player lands the seam hits on two slides
  in a row, its next lane is drawn toward that player's side (the usual tell, 20 ticks). The room stays sealed.

### Drops

- **Kept:** the Bronze Key (opens the treasure chest: zanite 4-8, sapphire beads, golden amber) and 7-9 carved stone.
- **Changed:** `minecraft:arrow` leaves the bronze reward table (cut gear).
- **Added:** the trophy part **Slider's Seam**, a Tinkers sledge hammer head shaped like the seam, with zanite stats.
  One epic Apotheosis gem per player (level 40). First kill sets `aether:exile/slider_slain` for the bestiary.

### Sound

The Aether's own (`aether:entity.slider.*`: ambient, awaken, collide, move, hurt, death) plus ours
(`exile_compat:entity.slider.*`):

| Event | Like |
| --- | --- |
| `wind_up` | a millstone dragging, rising a fourth |
| `seam_hit` / `seam_clang` | a clean chisel bite / a dead ring with sparks |
| `flinch` | a crack like ice on a pond |
| `ceiling_creak` / `drop` | old timber under weight / a single deep slam |
| `wall_grind` | a long low scrape through the floor |

### Build plan

- **Mixin** `SliderMixin` (Exile Compat): head of `customServerAiStep` hands the move choice to `SliderFight`; head of
  `hurt` applies the seam rule. The jar's `CrushGoal` stays (it is the anti-pillar answer); `BackOffAfterAttackGoal`
  and the jar's random move delay go.
- **`SliderFight`** (under 500 lines): phases, `STATE`, `SEAM_FACE`, `FACE_CRACK` (synced through an attachment, since
  we can't add data accessors to the Aether's class), the lane picker, the Compactor schedule.
- **Client:** `SliderSeamLayer` added to the Aether's renderer through `EntityRenderersEvent.AddLayers`.
- **Reused:** Telegraph lane and square marks, AttackDirector, FightBlocks (the walls), HollowCounter.
- **Data:** the reward table edit, the trophy part, the Unlock modifier, the bestiary page.
- **GameTests:** a pick on the trailing face hurts, on any other face does nothing; every lane shows at least 15 ticks
  before it moves; the Compactor stops at 11 by 13 and restores on reset; no player takes two hits within 20 ticks.
- **Scaling:** solo, no Grind and one Tremor ring; eight, Tremor rings capped at 6 and Cross-slides from 50%.

### Open questions

1. **Keys.** One Bronze Key per kill (the jar), or one per player present at a first kill?
2. **The Compactor's floor.** Stop at 11 by 13 (plan), or 9 by 11 in Standard too?

### Verdict

- (a) **Data only:** drop the arrow, add the gem and trophy, tune health. Cost: an hour. The fight stays a lone cube
  that slides and must be picked.
- (b) **Rework by mixin (recommended):** the seam, the tells, the ceiling phase and the Compactor. Cost: about a week
  and a half; one mixin, one state class, one layer; tied to Aether 1.5.10.
- (c) **Promote to a rung:** our own entity and model in Exile Frontier, a roster row. Cost: three to four weeks, and
  rung 5 already holds the Slag Regent and the Gale Orrery.

---

## The Valkyrie Queen

**Side boss beside rung 6 / Act 6 / level band 45-55 (the Queen is level 50).** **Fight:** about 4 minutes, 2 phases
(a third in Dissonant). **Status:** first slice built, uncompiled and not booted (#731): Exile Core's `ParryWindow`
(rule, hook, GameTest, the `exile_core:through_guard` damage that no shield stops), the shown turn order
(`ChallengeOrder`), her lunge on a tell, the lunge pair, the Salute and the Tilt (`exile-compat` `aether.QueenFight`,
a mixin on the jar's `ValkyrieQueen`). Still the jar's: thunder crystal (single), blink, melee. Not yet built: wing
beat, pillar strike, crystal pair, the hall dimming for the Tilt, the model layer and animations, our own sounds and
particles (vanilla stand-ins now), Dissonant, Hollow's feint, the arena's outside-damage rule, drops and scaling.
**Signature verb:** parry her lunge. Raise your guard on the flash of her lance and she is thrown off balance; dodge and
you only survive.

### Who it is

The silver halls are a sanctuary; she says so herself. Her valkyries rest there, and she asks ten of their medals from
anyone who wants to fight her, because she will only duel someone her own have already judged. She fights by the old
rule: a blow is met, not run from. Beat her at her own rule and she gives up the key with something like relief.

### Summon and arena

- **Call (jar, kept).** Talk to her. With ten Victory Medals in your inventory, "I'm ready, I have the medals right
  here!" hands them over and she answers "If you wish to challenge me, strike at any time." The fight starts on the
  first strike. The dialogue stays: it is the Aether's and it reads well.
- **Where.** Integrated Aether's `silver_dungeon_arena`: about 35 by 34 blocks, 19 high, five pillar pairs down each long
  wall, shallow water channels across the floor, the throne and treasure door in the north.
- **Arena rule.** The room, sealed by the tracker. Damage from outside the room is refused (new; the jar only bounds
  her teleports). She flies, so pillaring gives nothing, and she breaks placed blocks in her path (jar).
- **Who she fights.** She challenges one player at a time, in turn round the group, never by damage: the challenged
  player wears a silver ring of light over the head for her next three lunges. This replaces the jar's
  most-damage targeting, so the group can't pass her attention around, and every player has to learn the parry.

**The parry rule.** Her lunge lands at a fixed count. Its lance-tip flashes white 8 ticks before impact. A guard
(Tinkers travelers' or plate shield, or any Tinkers tool with Blocking) **raised within the 10 ticks before impact**
and facing her is a **parry**: no damage, she is thrown off balance (falls to the floor, 40 ticks, takes ×1.5), and a
bright clang ducks every other sound. A guard held longer than 10 ticks is a plain block: half damage, pushed 2 blocks.
No guard: full damage. A sidestep off the lane is always safe and gives nothing. Timing is checked on the server
against the tick the guard went up, so a ping of 100 ms costs 2 of the 10 ticks; the window is set so it still reads.

### Model

**Silhouette:** the Aether's Valkyrie Queen (0.8 by 1.95, her own model and texture), larger and armed. Renderer scale
1.3 (uniform, so texels stay square): about 2.5 blocks tall. Our layer adds:

| Part | Parent | Box (px) | Notes |
| --- | --- | --- | --- |
| `lance` | right arm | shaft 1 × 1 × 30 at (−0.5, 10, −28); vamplate 5 × 5 × 2 at (−2.5, 8, −4) | the tip box 1 × 1 × 4 is **glow** and flashes on the parry cue |
| `halo` | head | 12 segments 4 × 1 × 1 on radius 7, 3 px above the head | **glow**; dims through the fight |
| `wing_edge_l/r` | the Aether's wings | 1 × 1 × 16 along each wing's leading edge | **glow** on wind-up |

Texture `valkyrie_queen_kit.png` 64 × 32 with `_glow`. Single entity.

### Animations

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| lunge | event 70 | 25 + 6 | draws the lance back, wings flare; the tip flashes at 17; darts |
| unbalanced | event 71 | 40 | thrown back, wings fold, skids and kneels |
| salute | event 72 | 60 | plants the lance and raises it (phase change) |
| tilt | event 73 | 40 + run | flies to the far end, lowers the lance level, then charges |
| wing_beat | event 74 | 20 | rises one block, wings spread wide |
| blink | event 75 | 20 | fades into silver motes (the jar's teleport) |

### Attacks

#### Phase 1 (100% to 50%, about 110 s)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Lunge (every 60-80 ticks, at the challenged player) | 25 ticks: lance drawn back, wings flare, a rising silver chime; a 1.5-wide lane to the target, locked 10 ticks out; the tip flashes at 8 | she darts 12 blocks down the lane | parry on the flash; or sidestep the lane | 30% (block 15%) |
| Thunder crystal (every 300, at the player farthest from her) | 30 ticks: a crackling orb grows in her off hand, a hum | it drifts at walking pace, homing gently, for 200 ticks, and bursts on anything it touches | walk it into a pillar, or strike it (it bursts harmlessly; it can't be sent back) | 15% and slowed 40 ticks |
| Wing beat (two or more players within 3 blocks for 20 ticks) | 20 ticks: she rises, wings spread, an indrawn whoosh; a 4-block ring on the floor | everyone in the ring is thrown out | step back out of the ring | 10%, pushed 4 |
| Blink (after three hits on her without a lunge of hers landing, or when stuck) | 20 ticks: motes gather in a 2-block circle behind the challenged player; she fades | she appears there and lunges at once on a 15-tick tell (flash at 8) | turn round; parry or step | 30% |

**Transition (at 50%): the Salute, 60 ticks, can't be hurt.** She lands in the centre, plants her lance and salutes
the group ("This will be your final battle!", the jar's line). Thunder starts inside the hall: the pillars' capitals
crackle.

#### Phase 2 (50% to 0, or to 25% in Dissonant, about 120 s)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Lunge pair (every 60) | as phase 1; the second lane (at the next player in turn) is drawn when the first lunge fires | two lunges, 25 ticks apart | each challenged player parries their own | 30% each |
| The Tilt (every 400) | 40 ticks: she flies to the far end of the hall, lowers the lance level, a horn; a 3-wide lane down the hall's whole length at the challenged player | a charge at 1.5 blocks a tick | the challenged player parries head-on (she crashes to the floor, 80 ticks at ×2); everyone else leaves the lane; or dodge | 35% (block 20%) |
| Pillar strike (every 240) | 25 ticks: one pillar's capital crackles bright; a 3-block ring round its foot | lightning down the pillar and across the ring | step away from the lit pillar | 20% |
| Thunder crystal pair (every 300) | as phase 1, two orbs at two players | as phase 1 | as phase 1 | 15% each |
| Wing beat | as phase 1 | as phase 1 | as phase 1 | 10% |

### The memorable moment

**The Tilt.** The first comes right after the Salute. She rises to the far end of the hall and the light dims to the
lane: 34 blocks of floor lit silver from her to one player. The others step out. The challenged player stands alone at
the end with a shield up while thunder walks the pillars on either side. She comes down the hall with the storm behind
her; the tip flashes; the shield comes up. On a parry every sound stops for one clang, she is thrown off her lance, her
wings fold and she skids the length of the floor to the player's feet: 80 ticks at ×2 for the whole group. On a miss
she wheels round for a shorter pass at the next player in turn, so the Tilt always ends with someone taking it. Groups
remember who took the Tilt.

Built from `STATE` (TILT), the Telegraph lane, `ParryWindow` and an `ArenaScene` step that dims the hall's light
angelic stone (FightBlocks swap to the plain angelic stone and back).

### Difficulty and fairness

- **First attempt:** players hold their shields up the whole time (plain blocks, half damage, no stagger) and the fight
  drags; the Blink and the lunge pair catch them turned the wrong way. Lost in phase 2.
- **Mastery:** everyone parries on the flash and the group knows the turn order, so the next challenged player is
  ready. A skilled group spends half the fight with her on the floor.
- **Why deaths read as mistakes:** every lunge has 25 ticks of tell and a flash at a fixed count; the challenged player
  is marked three lunges ahead; a sidestep always works. No hit is above 35%.
- **Hardest combination:** a Tilt lane while a thunder crystal homes on a player in it. **Way out:** the crystal bursts
  on any block, so the player it follows walks it into a pillar off the lane while the challenged player keeps their
  eyes on the flash. The spacer keeps the crystal's earliest contact 15 ticks after the Tilt lands.

### Adds

None in Standard. Her valkyries are the dungeon's (the jar's spawners); their medals are the summon.

### Resonance modes

- **Dissonant, phase 3 (25% to 0):** she sheds her helm (a model part hidden) and fights without the salute. Lunges come
  in threes (three players in turn, 20 ticks apart). Two valkyrie wraiths (Aether valkyrie model, glow only, cap 2)
  stand at the throne and throw their own lunges at whoever she is not challenging; parrying a wraith dispels it and
  staggers her too. Tilt every 300. **Drop:** the modifier **Lunge** (sword or spear): a sprint-jump attack carries you
  4 blocks forward in a straight line to the first foe.
- **Hollow:** **"raise your guard early and she feints."** A player who raises a guard before the flash on two lunges in a
  row gets a feint next: she stops a block short at the flash, then strikes 12 ticks later after a second, doubled
  chime and a second flash.

### Drops

- **Kept:** the Silver Key (the silver reward chest: enchanted gravitite 2-4, sapphire beads, golden amber, zanite).
- **Added:** the trophy part **Queen's Lance-tip**, a Tinkers sword blade drawn from the lance, with gravitite stats.
  One epic Apotheosis gem per player (level 50). First kill sets `aether:exile/queen_slain`.

### Sound

The Aether's (`aether:entity.valkyrie_queen.*` interact, hurt, death; the thunder crystal's burst) plus ours:

| Event | Like |
| --- | --- |
| `lunge_windup` / `parry_flash` | a bright chime rising / a single high ping |
| `parry` | a shield struck hard, ringing, with all else ducked for 10 ticks |
| `tilt_horn` | one long silver horn |
| `wing_beat` | a heavy whoosh of feathers |
| `feint` | the chime twice, the second higher (Hollow) |

### Build plan

- **Mixins** on `ValkyrieQueen` (goals, `hurt`, `doHurtTarget`) forwarding to `QueenFight`. `AbstractValkyrie`'s
  lunge stays for ordinary valkyries; the Queen's lunge is ours.
- **`ParryWindow`** (new, Exile Core `combat/`): records the tick a player's guard went up (NeoForge's use-item start
  and `LivingShieldBlockEvent`), answers PARRY, BLOCK or HIT for an impact tick. It knows nothing of the Queen: any later
  duelist (and the Meridian's Dissonant wraiths here) uses it. Tinkers shields and Blocking tools go through vanilla
  blocking, so one hook covers them.
- **Reused:** Telegraph lanes, AttackDirector, ArenaScene, FightBlocks, HollowCounter.
- **GameTests:** a guard raised 1 to 10 ticks before impact parries; raised 11 ticks or more blocks for half; the
  turn order visits every player; no two lunge tells overlap; the Tilt lane shows 40 ticks ahead.
- **Scaling:** solo, no lunge pairs (she challenges the one player each time) and Tilt every 500; eight, lunge pairs in
  phase 1 and the Tilt picks two players in turn.

### Open questions

1. **Guards.** Shields and Blocking tools only (plan), or any held tool on right-click so no one needs a shield?
2. **Who she lunges at.** The shown turn order (plan), or the jar's most-damage target?

### Verdict

- (a) **Data only:** the jar's fight (lunge, teleport, thunder crystal), the gem and trophy. Cost: hours.
- (b) **Rework by mixin (recommended):** the parry, the turn order, the Tilt. Cost: about two weeks; `ParryWindow` is
  reusable.
- (c) **Promote to a rung:** rung 6 is the Warden; a second rung there is a roster change. Cost: about four weeks.

---

## The Sun Spirit

**Side boss beside rung 7 / Act 7 / level band 55-65 (the Spirit is level 60).** **Fight:** 4 to 5 minutes, 2 phases
(a third in Dissonant). **Status:** first slice built, uncompiled and not booted (#733): the rally rule (the
throw at a player, touches, the assisted pass in the striker's 30-degree cone or a slow lob, ready and the drive,
shatter on blocks, burst on a player not swinging, phase 2 melt), the freeze only from a driven crystal, Fire Minions
capped at 3, and the Last Cold whole (noon's closing ring and sunlight burn, the great crystal at four touches by three,
the retry halfway in with the flare, frozen 300 ticks at x1.5, sinking back to the floor). Code: `exile-compat`
`aether.SunSpiritFight` / `SunRally` / `SunCues`, mixins on the jar's `SunSpirit` and `IceCrystal`; the touch log, cone
pick and arc are Exile Core's `RallyPass` rule, with its test. Design calls: open question 1 as planned (three touches,
at least two players); 2 as planned (one per freeze, capped); only melee strikes touch. Not yet built: the fire crystal,
corona flare and sun dive tells, Zenith, the phase 2 floor (solar wheel, lava surge, ice every fourth), the crust and
frost as real blocks (FightBlocks; particles now), the great crystal drawn larger, the model layer and animations, our
own sounds (vanilla stand-ins now), Dissonant, Hollow, drops and the GameTests.
**Signature verb:** rally the cold. Keep the ice crystal in the air from player to player until it is cold enough, then
drive it into the sun.

### Who it is

It says it best: "I am a sun spirit, embodiment of Aether's eternal daylight. As long as I am alive, the sun will
never set on this world." It is the one fire the Aether allows; every other flame up here goes out. No blade touches
it. Only the cold it throws away, kept alive between hands long enough, can reach it.

### Summon and arena

- **Call (jar, kept).** Speak to it, over and over. Its eleven lines warn, mock and finally threaten ("As you wish, your
  death will be slow and agonizing."), and then it fights. Skeuomorphic and already written.
- **Where.** Integrated Aether's `gold_dungeon_arena`: about 37 by 36 blocks, 16 high, lava channels in the floor, gold
  inlays, the treasure door in the north. The forge piece before it has two Fire Minion spawners.
- **Arena rule.** The room, sealed. It flies a box inside the room (jar). It evaporates water and breaks placed blocks
  (jar), so walls and buckets give nothing.
- **Invulnerable except frozen (jar, kept).** Every blade, arrow and spell does nothing until it is frozen. While
  frozen (175 ticks, jar) it falls to the floor and takes everything.

**The rally rule (new).** An ice crystal leaves it with **one frost**. Each strike by a player adds a frost and sends the
crystal on an **assisted pass**: toward the nearest other player within 30° of where the striker is looking, in a slow
arc (0.6 blocks a tick, so the receiver has 15 to 25 ticks). With nobody in that cone, it flies where the striker
looks. At **three frost** (four players: three touches, at least two different players) it glows full blue-white and
rings; the next strike **drives** it straight at the Spirit, which freezes. A crystal that touches the floor or a wall
shatters. One that reaches a player who isn't swinging bursts on them (frostbite).

### Model

**Silhouette:** the Aether's Sun Spirit, a burning face in a corona. We keep its model and texture (2.5 by 3.4 blocks
by the entity table, read by order; check at the boot). Our layer adds a **corona ring** (16 segments 6 × 2 × 2 on
radius 30 px behind the head, **glow**, turning) whose size is the fight's clock in the set piece, and a **frost
shell** (the same boxes as the Aether's head, inflated 0.5 px, a frost texture) shown while frozen. Crystals keep the
Aether's models; our frost stages tint them (one, two, three) and the ready crystal gets a glow halo.
Textures `sun_spirit_corona.png` 64 × 32 and `ice_crystal_frost.png` 32 × 32, each with `_glow`.

### Animations

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| inhale (fire) / flicker (ice) | event 70 / 71 | 20 / 25 | corona contracts orange / corona flickers pale blue |
| flare | event 72 | 20 | corona swells white |
| dive | event 73 | 30 + 8 | rises to the ceiling, then drops |
| frozen | synced `STATE` | 175 | sinks to the floor, frost shell on, corona dark |
| zenith | event 74 | 80 | rises to the apex, corona at full size |
| last_cold | synced `STATE` | 300 | corona grows ring by ring |

### Attacks

#### Phase 1 (100% to 50%, about 120 s)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Fire crystal (every 50 ticks, at a player) | 20 ticks: it inhales, corona contracts, a rising hiss; the orange crystal forms | flies at 0.5 blocks a tick, homing for 60 ticks, then straight; bursts on blocks | sidestep, or strike it (it bursts; fire crystals can't be rallied) | 15% and 3 s of fire |
| Ice crystal (every fifth crystal, as the jar) | 25 ticks: corona flickers blue, a glassy chime unlike the fire hiss; the pale crystal forms | flies slowly (0.35) at a random player | swing to receive it: this is the rally | 10% to a player who doesn't swing |
| Fire trail (every 35 ticks while it moves, jar) | the fire itself, visible where it has passed | ground fire for 100 ticks | don't stand in it | 5% a second and fire |
| Corona flare (a player within 3 blocks for 20 ticks) | 20 ticks: corona swells white, a roar | a 3-block burst | step back | 25% and fire |
| Sun dive (every 300, from 75%) | 30 ticks: it climbs to the ceiling; a 3-block circle of light under its target, heat shimmer | dives onto the circle; a 5-block fire ring stays 100 ticks | leave the circle; stand inside or outside the ring, never on it | 30% |

**Transition (at 50%): Zenith, 80 ticks, can't be hurt.** It rises to the apex. The lava in the channels rises to the
floor's level and glows, the gold inlays blaze, and the hall's light goes white-gold.

#### Phase 2 (50% to 0, or to 25% in Dissonant, about 130 s)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Fire crystal pair (every 50) | as phase 1, two crystals | as phase 1 | as phase 1 | 15% each |
| Ice crystal (every fourth) | as phase 1 | its frost now **melts**: one frost lost per 60 ticks without a touch | rally faster | 10% |
| Solar wheel (every 400) | 30 ticks: four rays drawn on the floor from under it in a cross, spark trails showing which way they will turn | the rays burn and turn a quarter turn over 60 ticks | stand in a gap and walk with it | 25% a touch |
| Lava surge (every 360) | 30 ticks: the channels bubble and glow; 1-block strips beside them marked | lava spills one block out for 60 ticks | keep off the channels' edges | 20% and fire |
| Sun dive, Corona flare, Fire trail | as phase 1 | as phase 1 | as phase 1 | as phase 1 |

### The memorable moment

**The Last Cold (at 15%, every mode).** It climbs to the apex and becomes noon. The corona ring grows; on the floor, a
ring of white light closes in from the walls over 300 ticks, and floor outside it is sunlit and burns (5% a second).
It throws one great ice crystal, a block and a half across, slow and ringing. The group has to rally it four times
(at least three different players) and drive it home before the light reaches the centre, while fire crystals keep
coming. On the drive, frost runs out from the Spirit across the hellfire stone in a wave, the lava channels crust black,
the gold light drains to the crystal's blue-white, and it falls frozen for 300 ticks at ×1.5. If it dies there it says
the jar's last line: "Such bitter cold... is this the feeling... of pain?" If the great crystal shatters, noon flares
for 35% to everyone in sunlight and it throws a second, with the light ring already halfway in.

Built from `STATE` (LAST_COLD), the corona's synced size, GroundMarks' closing ring, FightBlocks for the crust and frost
(lava to basalt, hellfire stone to a frosted overlay, all restored after), and the rally rule with a four-touch count.

### Difficulty and fairness

- **First attempt:** the group treats the ice crystal as a dodge, or knocks it straight back (the jar's habit), and the
  crystal shatters on the Spirit's flank. Then the Last Cold catches them unpracticed.
- **Mastery:** players call passes, stand in each other's cones, and keep one player free of fire crystals as the
  driver. A skilled group freezes it every ice crystal.
- **Why deaths read as mistakes:** the ice crystal's chime and colour never match a fire crystal's; passes are slow and
  aimed at a player who can see them coming; every burn is shown before it lands.
- **Hardest combination:** a Solar wheel turning while an ice crystal is mid-rally. **Way out:** the wheel's gaps turn
  slowly (a quarter turn in 60 ticks), so the receiver walks with the gap and swings; the spacer never starts a wheel
  within 30 ticks of an ice crystal's throw.

### Adds

**Fire Minions** (the Aether's; jar: one each freeze). Cap 3 alive; more freezes add none until one dies. They chase
and burn; they die to anything. In the Last Cold, none spawn.

### Resonance modes

- **Dissonant, phase 3 (25% to 15%, then the Last Cold):** a **second sun**, a smaller corona that orbits the hall and
  can't be hurt, throws its own fire crystals. Ice crystals melt twice as fast. Sun dives come in pairs, both circles
  drawn at once. **Drop:** the modifier **Cinderwalk** (boots): walk on lava's surface for 20 ticks before you sink,
  once per 200 ticks (check against Tinkers' own boot modifiers before building).
- **Hollow:** **"pass along the same line twice and it burns that line."** If the same two players make the touches on
  two rallies in a row, the next time the crystal is struck between them it lays a fire trail along the pass line, with
  30 ticks of sparks on the line first.

### Drops

- **Kept:** the Gold Key (the gold reward chest: ambrosium blocks 2-4, enchanted gravitite, healing stone, sapphire beads).
- **Added:** the trophy part **Corona**, a Tinkers shield plate drawn as its corona, with gravitite stats. One mythic
  Apotheosis gem per player (level 60). First kill sets `aether:exile/sun_spirit_slain`.

### Sound

The Aether's (`aether:entity.sun_spirit.*` interact, activate, shoot fire, shoot ice, hurt, death) plus ours:

| Event | Like |
| --- | --- |
| `frost_touch` / `frost_ready` | a glass tap rising a step each touch / a clear bell |
| `drive` / `freeze` | a whistle into a crack / a deep groan of ice |
| `solar_wheel` | a slow turning roar like a kiln door |
| `noon` | a rising, swelling chord that ducks the room for the 300 ticks |
| `crust` | lava hissing to stone, rolling outward |

### Build plan

- **Mixins:** `SunSpiritMixin` (freeze only from a ready, driven crystal; schedule hand-off to `SunSpiritFight`);
  `IceCrystalMixin` (frost count, assisted pass, shatter on blocks, burst on a player not swinging).
- **`RallyPass`** (in the fight's package until a second consumer): the cone pick, the arc, the touch log. It is
  general (any struck projectile) and could move to the shared kit if another fight wants a pass.
- **Reused:** Telegraph rays and rings, AttackDirector, FightBlocks, ArenaScene (Zenith, the Last Cold), HollowCounter.
- **Check at #636:** that the pack's flameless rule (Exile Compat `Extinguishing`, placement events) leaves the
  Spirit's own fire trail alone. The plan wants it to burn: it is the one fire the Aether allows.
- **GameTests:** a crystal struck by one player and driven does not freeze it; three touches by two players then a
  drive does; a crystal on the floor shatters; the Last Cold fails cleanly into a second crystal; frost restores.
- **Scaling:** solo, two touches to ready and the Last Cold needs three; eight, four touches by three players and two
  ice crystals in the air in phase 2.

### Open questions

1. **Touches.** Three touches with at least two players (plan), or every touch by a different player (stricter)?
2. **Fire Minions.** Keep the jar's one-per-freeze (plan, capped at 3), or none, so the rally is the only pressure?

### Verdict

- (a) **Data only:** the gem and trophy; the fight stays "bat the fifth crystal, hit it while frozen". Cost: hours.
- (b) **Rework by mixin (recommended):** the rally, the phase 2 floor, the Last Cold. Cost: about two to three weeks;
  two mixins and a scene.
- (c) **Promote to a rung:** rung 7 is the Wither. Cost: about four weeks and a roster change.

---

## The Hands of the Meridian Observatory

Four fights in one place. The plans share this frame; each Hand then has its own plan.

**Renamed (Ian, 2026-12-13, #734, #3485):** the four are the **Hands**: the Hand of Winds, of Tides, of Suns and of the
Meridian, the hands of the observatory's clock, so the word Keeper is the Foundry Keeper's alone. The fight names
each mob as it lays itself over it (`entity.exile_frontier.hand.*`). Integrated Aether's tag
(`integrated_aether.keeper_of_*`), our classes (`WindKeeper`, `KeeperFight`), kinds and loot table ids keep the old
word, since no player reads them. Where a plan below still says "the Keeper" on its own, read "the Hand".

**Status:** built 2026-12-13 as layers on Integrated Aether's tagged mobs (#734; not compiled, not played):
`boss/aether/` on `boss/layer/LayerFight`, DESIGN-CALLS "The Meridian Hands' layers". The waking is split in code
(a Keeper sleeps in its cell until its act is open and no other is awake); the structure edit below is not made. Where
a plan says `WindKeeperEntity`, `TideKeeperEntity`, `SunKeeperEntity` or `MeridianKeeperEntity`, read `WindKeeper`,
`TideKeeper`, `SunKeeper` and `MeridianKeeper`. The kit models, the dazzle overlay and the dome's panes are art owed.

### The frame: the Stopped Clock

- **Where.** The observatory's summit hall (`meridian_observatory_summit_5`): about 27 by 27 blocks of open floor under
  a quicksoil-glass dome about 35 high, an alcove to the west with the two Meridian vaults, and a raised block to the
  east holding the three Hour stands (Create depots read by content observers). Four Keeper cells, each a trial spawner
  boxed by iron doors: Tides to the north, Winds to the south, Suns at the centre-west, the Meridian in the west alcove.
- **Split the waking (data, recommended with every option).** In the jar the three Hours together open all four cells.
  Give each stand its own redstone-link frequency so **each Hour opens its own Keeper's cell**: Winds and Tides at Act 6
  (their Hours come from the east wing and the flooded west room), Suns at Act 7 (its Hour comes from the sun forge).
  The Meridian's cell keeps the jar's rule (all three Hours set) and she stays calm until struck (jar), so she can wait
  for Act 7. This is an edit to one structure file (the links' frequency items), no code.
- **Arena rule.** No Nitrogen tracker here, so BossArena gives one: the summit hall is the arena; a Keeper that is
  dragged out walks home and heals to its phase top; it resets if no player is in the hall for 400 ticks, and its cell
  reseals with the Hour still set (step back on the stand to wake it again). Placed blocks crack over 40 ticks. Hollow
  shuts the hall's doors.
- **Each fight reshapes the dome** with FightBlocks and puts it back after: Winds adds perches and cloud, Tides floods
  the floor, Suns lights the glass, the Meridian blacks it out.
- **Route (b) for every Keeper** is our own entity in Exile Frontier, swapped into its trial spawner's `spawn_data`
  (the same structure edit): `WindKeeperEntity extends Breeze`, `TideKeeperEntity extends Bogged`,
  `SunKeeperEntity extends Blaze`, `MeridianKeeperEntity extends AbstractValkyrie` (the Aether's public class). Each
  keeps the tag `integrated_aether.keeper_of_*`, so Integrated Aether's no-friendly-fire rule and its advancements
  still work.
- **Drops (all four).** The trial spawner's eject stays (one per player present, vanilla's trial rule): 1-2 Victory
  Medals for Winds, Tides and Suns; the Meridian Key for the Meridian. Add one Apotheosis gem per player and 3-5 diamond
  beads to each eject table (named in the table; Ian, 2026-12-13: "beads are correct", #3485). No trophy parts: the Hours and the key are the trophies.
- **Name.** They are the Hands (Ian, 2026-12-13): "Keeper" is the rung-4 Foundry Keeper's word.

### The Hand of Winds

**Side boss at the observatory / Act 6 / level band 45-55 (level 50).** **Fight:** about 3 minutes, 2 phases (a third
in Dissonant). **Status:** a tagged vanilla breeze; this plan makes it a fight.
**Signature verb:** ride its blast. Step into its updraft charge on purpose and it throws you up to the perch it hides
on.

#### Who it is

The observatory turned its dome on the wind; this was the vane that told it which way. When the clock stopped it kept
the vane turning by itself. It hides high under the glass where the old instruments hung, and the only way up to it is
on its own breath.

#### Summon and arena

Its Hour on its stand opens its cell (the split above). When it wakes, six **perches** grow from the dome wall (brass
ledges, 3 by 3, at 8, 16 and 24 blocks, two at each height on opposite sides) and four **aercloud** patches (the
Aether's cold aercloud, which stops falls) settle on the floor. It perches. Like every breeze, it turns arrows and
thrown weapons aside (vanilla), so it has to be reached. Falls are survivable three ways: the aerclouds, Cling on any
wall, or the grace window after a missed perch (the fall's damage is capped at 20%).

#### Model

**Silhouette:** vanilla's breeze rig at renderer scale 2.0 (about 3.5 blocks; the jar's 1.6 is small for a boss), with
a brass hour-hand ring round its head and a vane fin. Parts of ours on vanilla's `head`: `hour_ring` (12 segments
4 × 1 × 1 on radius 9, **glow**, turning with wind-up) and `vane_fin` (1 × 8 × 10 at the back of the head). Vanilla's
wind texture is referenced; ours `wind_keeper_kit.png` 32 × 32 with `_glow`.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| charge / updraft | event 70 / 71 | 20 / 30 | rods spin up / the hour ring spins to a blur and lights |
| hop | event 72 | 15 | crouches, then leaps to a perch |
| downburst | event 73 | 25 | rises above its perch, wind rings spin downward |
| struck_down | event 74 | 100 | tumbles to the floor (set piece) |

#### Attacks

**Phase 1 (100% to 50%, about 80 s)**

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Gust bolt (every 40 ticks) | 20 ticks: rods spin up, a whistle; the bolt is slow and visible | bursts 2.5 blocks: thrown 4 blocks | sidestep | 10% |
| Updraft charge (every 120, at the floor near the group, never at a player) | 30 ticks: a bright 3-block ring on the floor where it will land, a rising chord | the burst throws anyone in the ring 12 blocks up, toward its perch | step in and jump on the chord's peak to ride it to the perch; or stay out | 0 (a missed landing: the fall, capped at 20%) |
| Perch hop (when struck on its perch, or every 200) | 15 ticks: it crouches; a swirl marks the perch it will land on | it leaps there | ranged players: it can't turn arrows aside in the air, so this is their window | none |
| Downburst (a player on its perch for 40 ticks) | 25 ticks: it rises, wind rings spin down over the perch | everyone on the perch is blown off | jump to a cloud, or Cling the perch's edge and climb back | 10%, off the perch |

**Transition (at 50%), 60 ticks:** it climbs to the top perch, the lower perches fold half away, two aerclouds blow
apart. **Phase 2 (50% to 0, about 90 s)** keeps Gust bolt (pairs), Updraft (now in chains of two: the second ring lights
on the perch the first throws you to) and Downburst, and adds **Cyclone** (every 400): 40 ticks of debris spiralling
round a column at the dome's centre, then 60 ticks in which the column lifts anyone within 6 blocks 20 blocks up and
lets go (step out of the column; or ride it, which reaches the top perch).

#### The memorable moment

**The climb to the crown (at 25%).** It goes up to the dome's crown, 35 blocks up, out of reach of every perch. Three
updraft rings light in sequence, ground to low perch, low to middle, middle to the crown, while gust bolts fly. The
group climbs its own wind. The first player to reach the crown and strike it knocks it out of the sky: it tumbles the
full height of the dome and lies on the floor for 100 ticks at ×1.5 while everyone dives after it, onto the aerclouds or
Clinging down the glass.

#### Difficulty, adds, modes

- **First attempt:** players dodge the updraft rings (every other boss taught them to leave rings) and never get up;
  then they get up and are blown off by Downbursts. **Mastery:** jump into rings on the chord, two players up, two
  below shooting the hops. **Fairness:** the updraft never hurts; falls are capped and the clouds are visible; every
  ring shows 30 ticks ahead. **Hardest:** a Cyclone while a chain of updrafts is lit. **Way out:** the column is a ride
  too; it reaches the top perch.
- **Adds:** none.
- **Dissonant, phase 3 (25%; the climb happens at 10% instead):** each perch crumbles after one visit and regrows in
  200 ticks; gust bolts come in threes. **Drop:** the modifier **Crosswind** (chestplate; the plan's Windward, renamed because the Iron Harrier's
  modifier holds that name, #3455): while you sprint, a projectile that hits you is turned aside, once per 60 ticks.
- **Hollow:** **"ride to the same perch twice and it shoots the perch."** Its next gust bolt lands on that perch as you
  arrive, with the perch's own vane spinning 25 ticks before.

#### Sound and build

Vanilla's breeze sounds plus `exile_frontier:entity.wind_keeper.*`: `updraft_chord` (a rising open fifth), `hop`, a
`downburst` rush, `struck_down` (a long falling whistle and a thud). Build: `WindKeeperEntity` (the gust bolt is its own
`BossShot`, `gust_bolt`, a spindle of white cloud wound tight, not the Breeze's wind charge, #2065; our `UpdraftCharge` projectile with a fixed launch), `KeeperPerches` (FightBlocks), the model
layer. GameTests: an updraft ring throws a player to within 1 block of its perch's height; a gust bolt hits nobody
within 15 ticks of their landing; perches and clouds restore. **Scaling:** solo, one perch per height and Downburst
off; eight, Cyclone every 300.

**Verdict.** (a) Data only: the split waking, health and level, gems and coins; the fight stays a big breeze. Cost: a
day. **(b) Our entity over the breeze (recommended):** perches, updrafts, the climb. Cost: about a week and a half.
(c) Promote: no rung fits (Act 6 is the Warden). Cost: about four weeks.

### The Hand of Tides

**Side boss at the observatory / Act 6 / level band 45-55 (level 50).** **Fight:** about 3 to 4 minutes, 2 phases (a
third in Dissonant). **Status:** a tagged vanilla bogged archer; this plan makes it a fight.
**Signature verb:** strand it. It can't be hurt while it stands in water, so lift it clear, shove it onto dry stone, or
catch it at the ebb.

#### Who it is

The observatory kept a tide clock in its flooded west room, a stone basin that rose and fell with a moon the Aether
never had. Its keeper drowned at its post and stayed. It brings its tide with it now, and while the water is round its
feet nothing reaches it.

#### Summon and arena

Its Hour opens its cell. The summit floods: FightBlocks fills the floor a block deep, leaving four **dry plinths** (3 by
3, a block high) and the stands' raised block dry. The tide runs a fixed clock: **flood** (two deep, 300 ticks),
**ebb** (drains to dry, 160 ticks), back again, each change shown 60 ticks ahead (the Hour on its stand chimes, water
marks on the pillars glow). **The strand rule:** in water it takes no damage (blows splash off, a hollow slap) and heals
0.5% a second; out of water it is **stranded** and takes everything. Three ways out:

- **Lift it:** a gravitite Uplift hit (its knockback resistance is set to 0.25, so a full hit lifts it about two blocks)
  strands it while it is airborne, about 25 ticks.
- **Shove it:** knockback onto a dry plinth strands it until it climbs down (40 ticks of floundering).
- **Catch the ebb:** the whole floor dries for 160 ticks, but it fights harder then.

No Uplift gear? Knockback and the ebb are enough; Uplift is only the fastest way.

#### Model

**Silhouette:** vanilla's bogged rig at renderer scale 1.8 (about 3.6 blocks), kelp-hung, with a drowned lantern for a
head-light and a driftwood bow drawn as a model part (so no cut vanilla bow or Neptune armour shows). Ours on vanilla's
parts: `lantern` (4 × 5 × 4 hung under the jaw, **glow** green), `stave` (1 × 24 × 1 in the left hand, string a 0 px
plane), `kelp` planes (8 × 12 × 0 on the shoulders). Texture `tide_keeper_kit.png` 64 × 32 with `_glow`.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| draw | event 70 | 20 | the stave drawn, lantern brightens |
| sink / surge | event 71 | 20 | sinks to the shoulders; surges along a lane |
| stranded | synced `STATE` | while dry | slumps, the lantern gutters, it flounders |
| tide_call | event 72 | 60 | raises the stave; the water answers |

#### Attacks

**Phase 1 (100% to 50%, about 100 s)**

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Bog volley (every 60 ticks) | 20 ticks: the bow creaks, the lantern goes bright green | three poisoned arrows at one player (its own `BossShot`, `bog_arrow`: a reed shaft fletched with fen grass, a green drip at the head; never a vanilla arrow, #2065) | sidestep, or duck under the water (arrows slow in water, as in vanilla) | 12% and poison 3 s |
| Riptide surge (a player within 6 while it is in water) | 20 ticks: it sinks, bubbles run along a 1.5-wide lane | surges the lane | sidestep | 25% |
| Undertow (every 200, at flood) | 30 ticks: a whirlpool ring opens at a drain, the water's surface streams toward it | for 60 ticks the water drags everyone within 8 toward the ring | sprint across the current, or stand on a plinth | 15% if you reach the ring |
| Rain of arrows (at ebb, every 80) | 25 ticks: the stave points at the sky; a 90° cone marked on the floor | arrows fall across the cone | leave the cone | 20% |

**Transition (at 50%), 60 ticks:** it calls the tide; the water rises to three deep at flood and two plinths sink, so
two stay dry. **Phase 2 (50% to 0, about 110 s)** keeps all four and adds **Tidal wave** (every 400): 40 ticks of the
water drawing back from one side (the floor shows dry there) and a rising roar; then a two-high wave crosses the dome.
Swim down under it, or stand on a plinth; anyone it catches is carried to the far wall (10%).

#### The memorable moment

**The low tide (at 25%).** It pulls the whole sea out. The water runs off the summit through the drains and keeps
going; the Keeper, stranded on dry stone for the first time, fires everything it has. But the tide is coming back as a
wall: a ring of water rises at the dome's edge, two blocks, then four, closing on the centre over 400 ticks. The group
has until the wall meets it. When the returning water arrives it lifts everyone off their feet; the Keeper is back in
its element and the cycle resumes on phase 2's rules, unless it is already dead on the sand.

#### Difficulty, adds, modes

- **First attempt:** swords splash off it in the water and the group fights only at the ebb, where Rain of arrows
  catches them. **Mastery:** shove it onto plinths at flood, Uplift it between volleys, burn the low tide.
  **Fairness:** the strand rule shows every time (the hollow slap vs a real hit); tides are on a clock shown 60 ticks
  ahead; waves show the dry side first. **Hardest:** Undertow at flood with a Tidal wave tell. **Way out:** a plinth
  answers both; the spacer never lands them within 15 ticks of each other.
- **Adds:** in phase 2, two plain bogged surface at the drains every 400 ticks (cap 2).
- **Dissonant, phase 3 (25%; the low tide comes at 10%):** the plinths sink one by one, and it moves at flood like a
  current (surges chain twice). **Drop:** the modifier **Undertow** (weapon): a full hit on a mob in water drags it a
  block toward you and keeps it from surfacing for 40 ticks.
- **Hollow:** **"strand it on the same plinth twice and it drowns the plinth."** Water bubbles up through that plinth
  for 30 ticks, then covers it for 400.

#### Sound and build

Vanilla's bogged sounds plus `exile_frontier:entity.tide_keeper.*`: `tide_bell` (the stand's chime, deep), `slap`
(a hollow splash, the "no damage" cue), `strand` (a gasp and a lantern gutter), `wave` (a rising roar). Build:
`TideKeeperEntity`, `TideClock` (FightBlocks water fill and drain, scheduled and restored), the strand rule in `hurt`.
GameTests: in water no damage; airborne after an Uplift, damage; on a plinth, damage until it climbs down; the water
restores on reset. **Scaling:** solo, the ebb lasts 240 ticks; eight, one plinth fewer and two Undertows.

**Verdict.** (a) Data only: the split waking, health, level, gems and coins; strip the cut Neptune armour and bow.
Cost: a day. **(b) Our entity over the bogged (recommended):** the tide clock and the strand rule. Cost: about two
weeks (the water fill is the work). (c) Promote: no rung fits. Cost: about four weeks.

### The Hand of Suns

**Side boss at the observatory / Act 7 / level band 55-65 (level 60).** **Fight:** about 3 to 4 minutes, 2 phases (a
third in Dissonant). **Status:** a tagged vanilla blaze; this plan makes it a fight.
**Signature verb:** look away when it flares. Its glare burns whoever is facing it, wherever they stand, so you turn
your back at the right moment and keep fighting by the floor's marks.

#### Who it is

The dome's glass was ground to gather the sun onto the instruments. The observatory set a keeper in the light to keep
the glass clean, and it looked into the focus until it became the focus. It cannot bear to be looked at, so it makes
sure anyone who does is blinded first.

#### Summon and arena

Its Hour opens its cell. The dome lights: every quicksoil-glass pane brightens. It hovers 8 to 12 blocks up. **The glare
rule:** on a Glare, every player whose view is within 60° of the Keeper takes the hit and is **dazzled** (a white
screen that fades over 40 ticks, with the tells still drawn through it). Walls and pillars do not help: the light
comes off the whole dome. Only facing matters, checked on the server from the player's look direction.

#### Model

**Silhouette:** vanilla's blaze rig at renderer scale 2.0 (about 3.6 blocks), a gilded sundial disc behind its head,
its twelve rods vanilla's. Ours: `dial` (24 × 24 × 1 behind the head, gnomon 1 × 8 × 6, the rim **glow**), and the eyes
**glow**. Texture `sun_keeper_kit.png` 64 × 32 with `_glow`.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| glare | event 70 | 30 | rods stop and point outward; the dial lights from the rim in |
| volley | event 71 | 20 | rods glow, smoke |
| ember_dive | event 72 | 20 + 6 | rods tuck, it rises 2 blocks, drops |
| gutter | event 73 | 100 | the dial goes dark, it sinks to the floor (set piece) |

#### Attacks

**Phase 1 (100% to 50%, about 90 s)**

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Glare (every 200 ticks) | 30 ticks: the glass brightens from the dome's rim inward, rods stop and point out, a rising bright hum, the screen's edge warms | everyone facing it is hit and dazzled | turn your back to it | 25% and dazzled |
| Fire volley (every 80) | 20 ticks: smoke, glowing rods | three embers at one player, paced as a blaze's volley (its own `BossShot`, `sun_ember`: a white-gold bead with a corona; never vanilla's small fireball, #2065) | sidestep | 10% each and fire |
| Sunspot (every 160) | 25 ticks: a 2-block circle of focused light under 1 to 3 players | it burns | leave the circle | 20% |
| Ember dive (struck in melee three times in 60 ticks) | 20 ticks: rods tuck, it rises; a 3-block ring under it | it slams down | step out | 20% |

**Transition (at 50%), 60 ticks:** one pane opposite it lights white: its **reflection**. **Phase 2 (50% to 0, about
100 s)** keeps all four, and the Glare comes as a pair: the Keeper, then 40 ticks later its reflection (a point on the
glass that lights 30 ticks before its flash), so the safe facing changes between the two. New, **Burning glass** (every
300): 30 ticks of a lane drawn across the floor, then a band of focused light sweeps along it at 0.3 blocks a tick.

#### The memorable moment

**Noon in the dome (at 25%).** Every pane blazes. It rises to the crown and three reflections light round the dome.
One pane stays dark, the dome's own shadow, and it walks round the glass over 300 ticks. Six glares come from the
Keeper and the reflections in turn; the only safe facing each time is toward the dark pane. Four players turn together,
pane by pane, backs to the sun, while it comes down toward them. After the sixth flash it gutters: the dial goes dark
and it sinks to the floor for 100 ticks at ×1.5.

#### Difficulty, adds, modes

- **First attempt:** players watch it to dodge fireballs and eat every Glare; then they learn to turn and lose track of
  the Sunspots. **Mastery:** turn on the hum, read the floor marks back-turned, melee from behind on the dive.
  **Fairness:** the Glare's tell is 30 ticks long, seen and heard and felt at the screen's edge; the dazzle never hides
  a tell; nothing else needs you to face it. **Hardest:** a Glare pair while a Sunspot is under you. **Way out:** step
  out of the circle while turning; the spacer keeps the Sunspot's landing 15 ticks from either flash.
- **Adds:** none.
- **Dissonant, phase 3 (25%; Noon comes at 10%):** glare triples from three points spaced round the dome, so no
  sideways facing is safe: **look at the floor** (a view pitched down past 50° is safe from all of them). **Drop:** the
  modifier **Glare** (shield): blocking with the sky behind you in daylight dazzles the attacker; it loses its target
  for 40 ticks.
- **Hollow:** **"turn the same way every time and it puts a sunspot where you look."** After three glares turned the
  same way (within 45°), the next one also drops a Sunspot where that player is looking, on the usual 25-tick tell.

#### Sound and build

Vanilla's blaze sounds plus `exile_frontier:entity.sun_keeper.*`: `glare_hum` (a rising bright tone), `glare_flash`
(a white crack), `reflection` (the same hum, thinner, from the glass), `gutter` (a wind-down like a kiln going out).
Build: `SunKeeperEntity`, `GazeCheck` (a player's look vector against a source, a cone; kept in the fight until a second
consumer), `DomeLight` (FightBlocks pane swaps), the dazzle overlay (client). GameTests: a player facing away takes
nothing; one facing it takes 25%; a pillar between them does not help; panes restore. **Scaling:** solo, glares every
260; eight, Sunspots on up to 4.

**Verdict.** (a) Data only: the split waking, health, level, gems and coins. Cost: a day. **(b) Our entity over the
blaze (recommended):** the glare, the reflections, Noon. Cost: about a week and a half. (c) Promote: rung 7 is the
Wither. Cost: about four weeks.

### The Hand of the Meridian

**Side boss at the observatory / Act 7 / level band 55-65 (level 62).** **Fight:** about 4 to 5 minutes, 2 phases (a
third in Dissonant). **Status:** a tagged Aether valkyrie; this plan makes it a fight.
**Signature verb:** keep a light on her. In the dome's false night she can be struck only inside ambrosium light, and
she snuffs any light that stands still.

#### Who it is

The meridian is the line the sun crosses at noon, and she was set on it to say when noon had come. She stopped the clock
herself, the lectern says, to keep it from ever being past noon. Wake her and she turns the dome to midnight, the only
night the Aether has ever had, because in the dark nothing can find her. Ambrosium is the one flame that still burns up
here.

#### Summon and arena

Her cell opens with all three Hours set (the jar's rule). She stays calm until struck (jar). On the first strike she
raises a hand and the dome's panes go black one by one over 60 ticks; the hall's lanterns and froglights go dark
(FightBlocks; #639's snuffed twins are reused for anything that has one). **The light rule:** she is **solid** within 5
blocks of a lit ambrosium torch, placed or held in either hand, and **shrouded** everywhere else: blows and arrows pass
through her with a whisper. A placed torch she has stood in the light of for 60 ticks is snuffed after a 25-tick
flicker (its flame shrinks and goes blue). Held torches can't be snuffed. Igniters stay banned in the Aether, so a
snuffed torch is spent: bring a stack. Held light is a server rule with a soft glow drawn round the bearer, not real
block light, so no dynamic-lights mod is needed.

#### Model

**Silhouette:** the Aether's valkyrie at renderer scale 1.6 (about 3.1 blocks), with a vertical ring round her, the
meridian line, and wings edged in light. Ours: `meridian_ring` (16 segments 4 × 1 × 1 on radius 22, standing north to
south, **glow**), `wing_edge_l/r` (1 × 1 × 16, **glow**), `key` (3 × 6 × 1 at the belt). In the dark, the glow parts are
what you see. Texture `meridian_keeper_kit.png` 64 × 32 with `_glow`.

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| night_lunge | event 70 | 25 + 6 | wing edges flare, lance arm back |
| meridian | event 71 | 30 | the ring turns to lie on a line across the floor |
| blink | event 72 | 20 | fades into motes (the Aether's teleport) |
| darkfall | event 73 | 30 | rises, wings spread, every nearby flame flickers |
| dawn | event 74 | 120 | death: the ring breaks open, light pours in (set piece) |

#### Attacks

**Phase 1 (100% to 50%, about 120 s)**

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Night lunge (every 70 ticks, at a player in turn) | 25 ticks: wing edges flare, a bell tone; a glowing 1.5-wide lane on the floor | she darts the lane | sidestep (she is often shrouded, so parrying gives nothing; that is the Queen's verb) | 30% |
| Meridian line (every 240) | 30 ticks: a line of light across the dome through her, north to south, sparks along it | the line strikes, 1.5 wide, wall to wall | step off it | 25% |
| Blink (when shrouded and struck at, or every 300) | 20 ticks: motes in a 2-block circle where she'll appear | she appears and lunges on a 15-tick tell | turn and step | 30% |
| Darkfall (three or more placed torches lit within 10 of her) | 30 ticks: she rises, every placed torch within 10 flickers blue | snuffs them all and a 4-block pulse | stand back; rely on held light | 15% within 4 |

**Transition (at 50%): Midnight, 80 ticks.** The last pane goes black, held torches' light shrinks from 5 blocks to 3,
and the three Hours on their stands begin to glow: the only fixed lights she can't put out (4-block pools). **Phase 2
(50% to 0, about 130 s)** keeps all four and adds **Eclipse** (every 400): 40 ticks of the last light fading, then 100
ticks in which every held light is down to 1 block; she hunts with lunges whose lanes still glow. It has no damage
window: survive it.

#### The memorable moment

**Dawn.** When she falls, the meridian ring breaks open and the black panes crack from the east one at a time, the
Aether's day pouring back in across the floor. The summit's stopped clock gives one great tick, then ticks steadily
for the first time, and the two vaults' faces light. It is the end of the observatory: the group started the clock.
Mid-fight, **Midnight** is the scene that changes how they play: the hall goes black but for three glowing Hours and
four small lights, and the group learns to fight her at the stands.

#### Difficulty, adds, modes

- **First attempt:** players place torches in a ring and swing at a shadow until Darkfall takes them all; the Eclipse
  then catches them spread out. **Mastery:** every player holds a torch in the off hand, two keep her between them,
  placed torches go down only to bait a Darkfall away from the stands. **Fairness:** her tells are glow, drawn on top of
  the dark; a shrouded swing whispers so a player knows why it failed; snuffing always flickers 25 ticks first.
  **Hardest:** Eclipse with a Meridian line. **Way out:** the line's sparks show in any dark; the spacer never lands the
  line within 15 ticks of a lunge.
- **Adds:** none in Standard.
- **Dissonant, phase 3 (25% to 0):** two valkyrie wraiths (glow only, cap 2) carry her snuffing to held torches (a held
  torch flickers 40 ticks, then dims to 1 block for 200, unless its bearer steps into a Hour's pool). **Drop:** the
  modifier **Lampbearer** (helmet): a held ambrosium torch lights the blocks round you for real (light 12 within 4), so
  nothing spawns at your feet (check against a dynamic-lights mod if the pack adds one).
- **Hollow:** **"keep the light in one place and she strikes the bearer."** A torch-bearer who stands within 2 blocks of
  the same spot for 100 ticks gets a Night lunge on a 25-tick tell even when it is not their turn.

#### Sound and build

The Aether's valkyrie sounds plus `exile_frontier:entity.meridian_keeper.*`: `midnight` (panes going dark one by one,
glassy ticks), `whisper` (the "shrouded" cue), `snuff` (a flame pinched out), `dawn` (one great clock tick, then steady
ticking under a rising chord). Build: `MeridianKeeperEntity extends AbstractValkyrie` (lunge and teleport from the
Aether's class; our schedule), `LightZones` (placed and held ambrosium light, a solid/shrouded test, snuffing through
`Snuffed`), `DomeLight` (shared with the Hand of Suns), and the Queen's valkyrie hooks for the lunge tells.
GameTests: a hit in held light lands, one outside does nothing; a placed torch in her light 60 ticks is snuffed after a
25-tick flicker; the Hours are never snuffed; panes and lanterns restore. **Scaling:** solo, she is solid within 7 of a
held torch and Darkfall needs 2 torches; eight, Eclipse every 300.

**Verdict.** (a) Data only: health, level, gems and coins on her eject; she stays a big valkyrie. Cost: hours. **(b)
Our entity over the Aether's valkyrie (recommended):** the false night, the light rule, Dawn. Cost: about two weeks,
sharing the Queen's valkyrie work. (c) Promote all four as one Meridian rung (an Act 6-7 fight in Exile Frontier with
the Hours as its gate). Cost: five weeks or more and a roster row; it would be the pack's only four-boss rung before the
Echoes.

### Open questions (the Keepers)

1. **Waking.** Split the summit's redstone so each Hour wakes its own Keeper, Winds and Tides at Act 6 and Suns at Act
   7 (recommended), or keep the jar's all-four-at-once brawl at Act 7?
2. **The name.** *Answered by Ian, 2026-12-13: "Hand of ...".* The question was: keep "Keeper of ..." beside the Foundry Keeper, or rename in the pack's lang (for example the Hand of
   Winds, the Hand of Tides, the Hand of Suns and the Meridian Hand, which also suits a stopped clock)?
3. **The clock theme.** The observatory's "stopped clock" sits near the Escapement's (a Reach boss). Keep it (the
   Keepers never lock time; the Escapement owns that), or recast the observatory as a star chart with no clock?

---

## Recommendations at a glance

**Ian's verdicts, 2026-11-29: (b) for all seven, and the Keepers split** (Winds and Tides at Act 6, Suns and the
Meridian at Act 7). Build issues: the Queen and `ParryWindow` #731, the Slider #732, the Keepers #734, the Sun Spirit
#733, the gem drops #739, the Keepers' levels #671.

| Fight | Set piece | Recommended | Cost of the pick |
| --- | --- | --- | --- |
| Slider | The Compactor: the room closes in | (b) mixin | about a week and a half |
| Valkyrie Queen | The Tilt: a joust down the hall, taken on a shield | (b) mixin, with `ParryWindow` in Exile Core | about two weeks |
| Sun Spirit | The Last Cold: rally one great crystal before noon fills the room | (b) mixin | two to three weeks |
| Hand of Winds | The climb to the crown on its own updrafts | (b) our entity over the breeze | about a week and a half |
| Hand of Tides | The low tide, with the sea coming back as a wall | (b) our entity over the bogged | about two weeks |
| Hand of Suns | Noon in the dome: turn your backs together | (b) our entity over the blaze | about a week and a half |
| Hand of the Meridian | Midnight in the dome, and Dawn when she falls | (b) our entity over the valkyrie | about two weeks |

Whatever Ian picks, the data-only fixes are worth doing now: drop the bronze chest's arrow, add gems and coins to the
seven reward tables, set the Keepers' levels, and split the observatory's waking. Build order if (b) is taken
throughout: the Queen first (it lands `ParryWindow` and the valkyrie hooks the Meridian reuses), then the Slider, the
three lesser Keepers, the Meridian, and the Sun Spirit last (the most new parts).
