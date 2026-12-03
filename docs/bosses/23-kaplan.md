# Kaplan, Lieutenant of Einhar

**Rung / act / level band:** the Core's boss, Act 10, beside the four Reaches; monster level 95 in the 90-100 band.
**Fight:** 8-10 minutes (target 9 for four on-band players), 3 phases (4 in Dissonant). **Status:** new; the arena
(Kaplan's Keep) is built and waits on a client look ([#1943](https://github.com/cybersicilian/exilecraft/issues/1943)); the fight is [#1942](https://github.com/cybersicilian/exilecraft/issues/1942).
**Signature verb:** drop the floor under him. Cut out the keys of the bay he stands on, so the bay falls into the Pit
with him on it, and lose that floor yourself.

Ian, 2026-12-03: "The final boss that you fight in the Core is Kaplan, Lieutenant of Einhar. There should be a massive,
imposing, Bowser-esque arena in the core." The Bowser beat is the villain's keep over lava with a bridge that drops
him into it. Here it is the pack's own fight: the keep is the arena, and you bring down the floor yourself.

What the verb is not: the Drill Abbot's floor is dug for cover, and nothing falls. The Foundry Keeper is lured under a
sluice the arena works for you. Here the group destroys its own arena on purpose. Every bay that drops him is floor
nobody stands on again this phase, and he cuts bays too. The lever is a condition, not a device: **a bay with no key
holding it falls**. A key takes damage from anything, so blades, shot, blasts, fire, a Create drill or saw on a
contraption, and servants all meet it (#1130). No held use, so it is not a seventh arena device.

## Concept art

Drawn with ChatGPT through Codex on 2026-12-03 (Ian asked for it). Each prompt is in a text file beside its image in
`docs/art/kaplans-keep/`. These set the look, not the measures: the keep's measures are `KeepPlan`'s and the model's
are the table under Model. The sheet draws the clamp larger than its boxes.

| | |
| --- | --- |
| ![The approach](../art/kaplans-keep/concept_approach.png) | **The approach.** From the Causeway's mouth: the two colossi, the curtain and gatehouse, and the donjon with its axe banners over the Hearth's lava |
| ![The Great Span](../art/kaplans-keep/concept_span.png) | **The Pit Hall.** The Span's oak bays on their piers, the lavafalls and fire cages, and Kaplan on his feet before Einhar's empty throne |
| ![Kaplan](../art/kaplans-keep/concept_kaplan.png) | **Kaplan's model sheet.** Hooded and stooped, with the domed earth clamp in three iron hoops and three smoking vents, and the bearded felling axe. A player stands beside him for scale |

## Who it is

Kaplan was Einhar's under-woodward: his lieutenant, in a woodward's old sense, the one who held the wood in his stead.
He was also master of the colliers who burned the coppice's rods to charcoal. When the order cut the furnaces down to
a heat that isn't wood's, the colliers left the coppice. They did not go home: Kaplan took them down after the heat,
under the Foundry, under the Nether, to the Core, where a fire never needs a tree. In the autumn of year 59 the order
wrote that it buried Einhar under his first oak. **The grave is empty** (Ian, 2026-12-03): the woodward went below
after his colliers, and Kaplan serves him still. They hauled the Grove's bell-frame oaks down for the Span and for the
throne on the dais. That throne is Einhar's. Kaplan stands before it and never sits. He fights because nobody passes
to his master.

The voice rule holds: nothing says this. The keep shows it. The Span and the throne are oak, which nothing in the Core
grows. The colliers' clamps still smoke in the Bailey. His colossi carry a felling axe, not a sword. The throne is
too big for him and has never been sat in. In the donjon, Einhar's tally goes on past year 59 in his own hand (a lore
book, #1944). Where Einhar is now, and what he has become, stays open.

## Summon and arena

**Kaplan's Keep** stands at the Core's centre (0, 0), the heart of the world, in the **Hearth**: a cavern carved into
the Core's terrain 300 blocks across and 150 high over the lava sea. Built 2026-12-03 in Exile Wilderness: the
cavern and the plinth the keep stands on are the density function `exile_wilderness:hollow` in
`worldgen/noise_settings/core.json`, and the keep is the structure `exile_wilderness:kaplans_keep` (`world/keep/`;
every position is in `KeepPlan`). New Core chunks only: Core ground generated before this keeps its old rock.

| Part | Where (x east, z south, y walk level 0) | What it is |
| --- | --- | --- |
| The Causeway | x ±5, z 71 to 143 | An arched bridge, 73 blocks over open lava, from a mouth in the cavern wall. Braziers and lanterns on its parapets |
| The Forecourt | x ±40, z 51 to 70 | Paving at the Causeway's head. **Two colossi of Kaplan**, 38 blocks tall on 15-block pedestals at x ±19, each with a smoking clamp on its back and a felling axe planted before it |
| The curtain and gatehouse | x ±52, z 40 to 50, 36 high | Spiked battlements, an arched gate with a raised portcullis, two gate towers (48 high) and four corner towers (60 high) with lit slit windows and braziers |
| The Bailey | x ±46, z 9 to 39 | The colliers' yard: lean-to sheds of mud brick, four charcoal clamps smoking, timber stacks. The garrison waits here (follow-up) |
| The inner wall and Pit Gate | z 0 to 8, 44 high | The gate into the Pit Hall. Its portcullis drops in Hollow |
| The Pit Hall | x ±29, z -1 to -92, walls 56 high | Open to the cavern roof. Its walls run sheer from the lava to the battlements. Lava pours from four niches into the Pit's side gaps, and six fire cages hang on chains from the roof |
| **The Great Span** | x ±10 (21 wide), z -5 to -71, over the Pit (x ±24) | **Five oak bays, 11 deep, on four stone piers, 3 deep**, all at walk level. The Pit's side gaps (x 11 to 24) drop 40 blocks to the lava. Each bay rests on five stripped-oak bearers seated in the piers. Lanterns stand on the piers' corners |
| The dais and throne | z -72 to -92 | Four steps up to a throne for a giant: the seat at 9 blocks, its back of bell-frame oak bound in iron to y 30, crowned with oak spikes |
| The donjon | x ±30, z -93 to -114, 84 high | Behind the throne, with corner turrets to 94, rows of lit windows and two great hangings of his axe |

**The call.** None. He stands guard before the empty throne. The fight starts when a player steps onto the first bay.
He takes up his axe (80 ticks, untargetable) and walks down the dais.

**Keys.** Each bay is held by four keys: iron pins through its bearers' ends at the bay's corners, at deck level by
the edges. They are fight entities on the bearer ends, shown as iron wedges. A key's health is 6% of Kaplan's
on-band health, scaled for the group. When a bay's last key goes, the bay **creaks for 50 ticks** (it sags a pixel,
dust falls from its sills, the timbers groan), then falls into the lava and burns. Anyone on it has 50 ticks to step
off. Kaplan is too heavy to: he needs 60 ticks to leave a bay at a walk.

**The arena rule.**
- **Floor.** The fight floor is the Span, the landing inside the Pit Gate and the dais. Masonry and timber can't be
  broken while he lives. Only keys break.
- **Placed blocks char.** A block placed on the Span, the dais or over the Pit chars at once and crumbles after 100
  ticks: you can't bridge a fallen bay or build a pillar. Contraptions keep their honest cost. A Create drill on a
  cart, carried in and run at a key, is allowed (creativity), and the rule takes its scaffolding away.
- **Falling.** A player who drops into the Pit lands on its slag crust. The colliers' ash hoist hooks them and hauls
  them back to the landing over 100 ticks (they can't act and can't be hit) for 20% of their health and Burning.
  Falling costs time, never a life.
- **The box and fliers.** The fight's box is the Pit Hall from the lava to y 40. Above it the Core's heat haze sets
  fliers burning in a way that can't be put out until they come down. Every attack aims in 3D.
- **Leash and reset.** Kaplan never leaves the Pit Hall. If no player is on the floor for 600 ticks, he walks back
  to his throne and heals to his phase's top, and the fallen bays are restored (FightBlocks).
- **Hollow seal.** The Pit Gate's portcullis drops when the fight starts and lifts on a win or a wipe.

**Never stuck.** During each phase change (the Climb, below) chains from the donjon re-lay every fallen bay but one, so
the Pit keeps one gap per phase. If no bay is standing at any moment, the King's Bay (bay 5, against the dais) is
re-laid at once. The last fall always has a floor to fall through.

## Model

**Silhouette:** a hooded giant, stooped, with a domed charcoal clamp on his back smoking from three vents, and a
bearded felling axe as long as he is tall. 9 blocks tall, 6 across the shoulders, 4.5 deep with the clamp.

**GeckoLib** (Ian allows it for bosses, 2026-11-29), because the fight needs what keyframes do badly: the clamp
sheds in stages by bone visibility, there is a long blended wind-up, bite and wrench on the axe, and the fall and
climb chain into each other. Boxes only, Box UV, 1/16 texel, scale 1.

| Bone | Box (px) | Pivot | Notes |
| --- | --- | --- | --- |
| root / hips | 48 x 16 x 32 | 0, 64, 0 | Belt with a gilded buckle |
| thigh L/R, shin L/R, foot L/R | 18 x 32 x 18, 16 x 32 x 16, 20 x 8 x 26 | hips ±14 | Bound in iron at the knee |
| torso | 88 x 40 x 40 | 0, 80, 0 | Stooped 10° forward. Sling strap across it |
| clamp_base, clamp_mid, clamp_cap | 72 x 40 x 40, 56 x 16 x 32, 32 x 12 x 24 | torso back | Earth and turf over a burning stack. **Phase 2 hides the hoops, phase 3 hides all three**, leaving the fire bone |
| clamp_hoop ×3 | 76 x 4 x 44 | clamp_base | Iron bands |
| vent ×3 | 8 x 12 x 8 | clamp_cap | Smoke and embers come from here |
| fire (hidden until phase 3) | 64 x 48 x 36 | torso back | Open flame: the glow layer's main part |
| upper arm L/R, forearm L/R, hand L/R | 20 x 44 x 20, 22 x 44 x 22, 22 x 20 x 22 | shoulders ±44 | |
| hood, hood_peak | 28 x 28 x 28, 12 x 8 x 16 | 0, 120, 0 | |
| mask | 20 x 16 x 2 | hood front | Eye slits and a breath vent |
| axe_haft | 6 x 120 x 6 | right hand | Oak, iron-shod |
| axe_head, axe_beard | 40 x 36 x 4, 20 x 16 x 4 | haft foot | The beard hooks (phase 2 on) |

**Texture** 256 x 256. **Palette**, the Core's look: soot black, charcoal grey, clay red-brown (#7A3E22), iron
(#5A5F66), oak (#8B6A3E), ember (#FF7A1A). **Glow** (`AutoGlowingGeoLayer`): the clamp's seams, the mask's eyes and
vent, the vents, the axe's edge when it is raised, and the whole fire bone in phase 3.

**Multipart** (BossParts): the body, the clamp (hits there take ×0.5 in phase 1, since it is earth) and the axe head
(a clang part: no damage, a spark). One entity with three PartEntity hitboxes, so the hitboxes match the drawn shape
while he stoops and swings.

## Animations

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | state IDLE | loop 80 | Breath in the shoulders; the vents puff on the out-breath |
| walk | state WALK | loop 40 | Heavy, the clamp swaying; 1.5 / 2.2 / 2.6 blocks a second by phase |
| rise | event 70 | 80 | Turns from the throne and takes up the axe |
| fell_windup, fell_bite | events 71, 72 | 30, 6 | Axe back over the hood, edge glowing; down into the deck |
| axe_stuck, axe_wrench | state STUCK, event 73 | 50, 20 | Hauling at the haft, one foot on the deck; it comes free |
| stamp | event 74 | 20 | One foot up, down |
| vent | event 75 | 25 | Hunches; the vents glow, then smoke |
| coal_throw | event 76 | 20 | Reaches back into the clamp and lobs |
| hook | event 77 | 25 | Turns the axe beard-first and sweeps it in |
| charge | event 78 | 30 + run | Crouch and roar, then a run with the axe low |
| fall | event 79 | 40 | Arms thrown out as the bay goes |
| climb | state CLIMB | 100 | Axe driven into a pier's face, hauling up hand over hand |
| shed | event 80 | 20 | Hoops burst (P2) or the clamp's earth sloughs (P3) |
| last_hang | state HANG | 40 | Hanging from the dais lip by the axe |

## Attacks

Damage is a share of an on-band player's health. Every tell names its ticks. At most two tells are in flight
(AttackDirector), and after a hook or a throw-up a player has 40 ticks of grace.

**A fall.** When the bay he stands on falls, he goes down with it. Weapons wear him down to his phase's line (66%,
33%, 0) and no further: at the line he is **Unbowed**, takes no damage, and fights on until he falls. A fall at the
line ends the phase. A fall before it takes 20% of his health and he climbs back into the same phase, so an early
drop is a big hit that costs a bay. Fire doesn't hurt him, but it burns keys.

### Phase 1, Smoulder (100% to 66%)

His clamp is whole. He is slow, and his axe sticks.

| Attack | Tell | Effect | Counterplay |
| --- | --- | --- | --- |
| Felling Stroke | Axe raised behind the hood, edge glowing; an ember lane 3 wide, 9 long on the deck; a long breath (30) | 45% in the lane. Any key in the lane takes 40% of its health. The axe **sticks for 50 ticks**, then needs 20 to wrench free | Step out sideways. The stick is the window: he can't leave the bay while the axe is in it |
| Stamp | A foot lifts; dust shakes from the bay's sills (20) | Everyone on his bay or pier is thrown up 2 blocks, 15% | Be on another bay, or jump as it lands |
| Clamp Vent | Vents glow and hiss (25) | Smoke rolls out in a ring 3 to 8 blocks from him: Blindness 3 s, 10% | Stand inside 3 or beyond 8 |
| Coal Throw | He reaches back into the clamp (20); a landing circle of radius 3 marks the farthest player | 25%; the spot burns for 100 ticks and burns a key it lands by | Leave the circle, or let it land by a key you want gone |

### Phase 2, Flare (66% to 33%)

The Climb burst his hoops. Fire leaks from the clamp, and he is quicker.

| Attack | Tell | Effect | Counterplay |
| --- | --- | --- | --- |
| Double Fell | As the Stroke, twice: the second lane follows the nearest player, 40 ticks after the first | 45% each. Only the second sticks | Dodge the first, read the second lane |
| Bearded Hook | Axe turned beard-first; a 90° cone 5 long marked (25) | Hooks the first player in the cone to his feet: 15%, Slowness 1 s, then 40 ticks' grace | Leave the cone, or take it on a shield |
| Ember Wake | Passive: where he walks, embers burn for 60 ticks, plainly drawn | 5% a second standing in them | Don't follow in his steps |
| Stamp, Vent, Coal Throw | As phase 1 | Coal Throw throws two | |

**Colliers** come out of the Bailey through the Pit Gate in pairs (below) and re-peg keys you cut.

### Phase 3, Blaze (33% to 0)

His clamp is gone. He burns in the open and takes ×1.25 from everything.

| Attack | Tell | Effect | Counterplay |
| --- | --- | --- | --- |
| Charcoal Rain | Axe into a pier, the pier glowing; the fire cages swing (30). Six circles of radius 2 marked across the Span | Coals fall in the circles over 40 ticks, 25% each. At least one pier is always left clear (the way-out check) | Read the circles and stand clear |
| Blaze Charge | Crouch and roar (30); a lane to the far end of the next bay | He runs it: 40% and a throw. A charge onto a bay with **one key left** tears it out under his own weight, and the bay drops with him | Step aside, or leave one key on the bay he'll charge onto |
| Double Fell, Bearded Hook, Stamp | As before | Stamp throws embers | |

**Phase changes: the Fall and the Climb.** The bay creaks and drops, and he falls with it into the lava, which bursts
up the Pit in a column of sparks. Sixty ticks later he climbs a pier hand over hand on his axe (100 ticks,
untargetable), shedding what is left of his clamp, and steps onto the dais. Meanwhile the donjon's chains run out and
re-lay the fallen bays but one.

## The memorable moment

**The Last Fall.** At his last line he is Unbowed. He walks to the King's Bay, the one against the dais, plants his
axe and stands. He won't step off it. He throws everything from there: Charcoal Rain without pause, Double Fells down
the Span, the Hook for anyone close. Its four keys have doubled health. The group must cut them out under fire, two
by the dais and two by the pier. When the last one goes, he roars, the bay drops, and he catches the dais lip with his
axe and hangs (40 ticks). Any hit to his hands lets him go. He falls into the Core's heart. The lava climbs the Pit in
a column and falls back. Einhar's empty throne cracks and topples after him. The lavafalls stop, the cages gutter out, and the
Hall goes dark but for the lava.

Built from ArenaScene (the hang and the fall), FightBlocks (the throne's blocks as falling blocks, which stay fallen
after a first kill) and the keep's own fire (the lavafall sources and cage fires removed).

## Difficulty and fairness

- **A first attempt** chips him to 66% and finds he won't go further. Groups learn the Stroke's stick by accident, and
  most wipes come in phase 2, from Colliers re-pegging a prepared bay while the Double Fell's second lane catches
  someone. Most first deaths come from standing in the Stroke's lane or following his Ember Wake.
- **Mastery:** cut three keys of a bay ahead of him, bait the Stroke onto it, and take the last key within 20 ticks of
  the bite. The bay falls (50) before he frees the axe (50 + 20). An early drop each phase saves a minute. A skilled
  group loses two bays all fight and finishes in seven minutes.
- **Every death is yours.** Every lane, circle and cone is drawn on the deck before it lands. A fall costs time, not a
  life. Fire and lava never reach the floor unannounced. Coals land only in marked circles, and a pier always stays
  clear.
- **The hardest combination** is phase 3's Charcoal Rain with a Blaze Charge lane through the only clear pier. Way
  out: the Charge lane is drawn 30 ticks before the Rain's circles land, and the AttackDirector never places both on
  one cell. The landing and the dais are outside every Rain.

## Adds

**Colliers** (phase 2 on): soot-black workers, 1.8 blocks, leather aprons and iron mallets (a small HierarchicalModel).
They come two at a time from the Pit Gate every 60 s, at most four alive. Each walks to the nearest bay that has lost a
key and hammers one back in over 60 ticks, with a loud, plain mallet ring. They have 10% of a player's health in
hits and don't attack. They are the reason to keep someone on the landing. In Hollow they come from phase 1.

## Resonance modes

- **Dissonant** adds **the Kiln** at 15%: he sets the standing bays alight. A burning bay loses a key every 10 s
  unless someone beats the fire out (breaks its fire blocks). The group chooses which floor to save. Modifier drop:
  **Smoulder** (Tinkers, Dissonant only): hits on a burning target stack; at five stacks its fire can't be put out
  for 5 s.
- **Hollow** counter: cut a bay ahead of him twice and he reads it. From then on he won't set foot on a bay with fewer
  than two keys. The answer is to cut a bay from whole inside the Stroke's 70-tick window: four keys in time, not one.

## Drops

| | First kill (one per player present) | Repeat |
| --- | --- | --- |
| Core | None: Act 10's gates are the Reach keys (as the Hollow Star has none) | None |
| Material | **Bellwood**, charred bell-frame oak (Tinkers handle and binding). Its one role is **Unpinning**: double damage to keys, weak points, linked shields and a boss's breakable parts. It takes out what holds | 1 to 2 |
| Trophy | **Kaplan's Beard**, the axe's bearded edge (trophy part) | 25% |
| Relic | **Fellshot** (barrel): shots against a held thing (a key, a weak point, a shield) hit three times as hard; slow to fire. "Cut what holds him." | First only |
| Gems | Apotheosis gems at Act 10 rarity | As the Reaches |
| Coins | Platinum | Platinum |

**He comes back** (Ian, by card). Seven days after a kill the lavafalls run again, the colliers have re-laid the Span,
and he stands guard again. The throne stays fallen after the first kill, and he guards its stump.

## Sound

`kaplan.breath` (a bellows rumble, idle), `kaplan.roar`, `kaplan.axe_windup` (a long draw of breath), `kaplan.axe_bite`
(an axe into green oak), `kaplan.axe_wrench`, `kaplan.vent` (hiss and cough), `kaplan.coal_throw`,
`kaplan.coal_land`, `kaplan.hook`, `kaplan.climb` (iron in stone, a grunt each pull), `kaplan.last_fall` (a roar into a
long rumble), `keep.key_crack`, `keep.bay_creak` (timber groaning, 50 ticks), `keep.bay_fall` (a crash, then lava
hissing), `keep.hoist` (chain and winch), `collier.mallet` (a ringing peg). The Hall's ambience is the lavafalls and
the cages' fire.

## Build plan

**Built (Exile Wilderness, 2026-12-03):** the Hearth (`world/noise/Hollow`, the Core's noise settings), the keep
(`world/keep/`: `KaplansKeep` structure and piece, `KeepPlan` positions, `KeepWards` approach and walls, `KeepHall`
Span, throne and donjon, `KeepColossus`), the structure set at the Core's centre, and `KeepPlanTest` (the terrain's
plinth is the keep's). Not yet seen in a client ([#1943](https://github.com/cybersicilian/exilecraft/issues/1943)). The garrison, the Causeway's spits, the donjon's lore and the keep's name: [#1944](https://github.com/cybersicilian/exilecraft/issues/1944).

**To build (Exile Frontier, `boss/kaplan/`, [#1942](https://github.com/cybersicilian/exilecraft/issues/1942)):**
- `KaplanEntity` on FrontierBoss: phases with lines that only a fall crosses, Unbowed, the Climb and the Last Fall as
  ArenaScenes. `KaplanModel` and the GeckoLib files.
- `SpanKey`: a linked weak point (the Linked adds and weak points primitive), 20 of them, health group-scaled,
  damaged by any source including fire and blocks broken against it.
- `SpanBays`: each bay as FightBlocks. It falls as falling blocks after the creak, is restored on reset, and is
  re-laid at the Climb. This is the first consumer of FightBlocks' template snapshot and restore.
- `AshHoist` (the fall catch, from BossArena), `CollierEntity`, the char rule for placed blocks (BossArena's placed-block
  policy).
- **The Span's positions:** Frontier doesn't depend on Exile Wilderness. Copy the Span's numbers into
  `KaplanArena`, and add a GameTest in the Core that checks them against the built keep's blocks.
- Reused: BossArena (leash to the Pit Hall's box), Telegraph and GroundMarks (lanes, circles, cones),
  AttackDirector (two tells, grace, way-out check), HollowCounter.
- **GameTests:** a bay falls 50 ticks after its last key; a fall at the line ends the phase and one above it takes
  20%; the Climb re-lays all but one bay; no moment without a bay; the hoist returns a fallen player; a leash reset
  restores the Span.
- The bestiary page (a scholarly account, `docs/bestiary.md`), the ledger row in `bosses.csv`, the Reckoning Board
  row once the entity is registered, the relic row in `gen_gun_forms.py`.

## Open questions

Settled by Ian's card, 2026-12-03 (docs/progression/DESIGN-CALLS.md, the Kaplan section):

- **Einhar's grave is empty.** He went below, and Kaplan serves him still. This changes the Grove's canon: the burial
  line stays as what the order wrote.
- **Ladder:** a fifth Act 10 front beside the Reaches, optional to the Hollow Star.
- **Repeats:** the fire relights seven days after a kill.

Still open:

1. **Where Einhar is now**, and whether the group ever meets him. Kaplan is the Core's last fight, so Einhar is not
   fought there. He could stay unseen (the tally and the empty throne are all of him), or appear in a later plan.
