# Kaplan, Lieutenant of Einhar

**Rung / act / level band:** the Core's boss, Act 10, beside the four Reaches; monster level 95 in the 90-100 band.
**Fight:** 12-14 minutes (target 13 for four on-band players), 4 phases and the Last Fall (Dissonant changes the
fourth). **Status:** the fight is built whole but not compiled or played (slice 3, 2026-12-13); the arena (Kaplan's Keep) is built and waits on a client look
([#1943](https://github.com/cybersicilian/exilecraft/issues/1943)); the fight is
[#1942](https://github.com/cybersicilian/exilecraft/issues/1942), his look [#2067](https://github.com/cybersicilian/exilecraft/issues/2067).
**Signature verb:** drop the floor under him. Cut out the keys of a bay he stands on, so it falls into the Pit under
him, and lose that floor yourself. Under one foot it brings him low; under both, he falls.

Ian, 2026-12-03: "The final boss that you fight in the Core is Kaplan, Lieutenant of Einhar. There should be a massive,
imposing, Bowser-esque arena in the core." Later the same day: "Kaplan should be a multi-phase, complex, detailed,
intricate boss to fight. He should be massive and challenge many things at once." Asked how big, he chose his statues'
size: so he is a giant 38 blocks tall, as tall as his colossi, on a timber bridge widened to 31, and the fight runs four
phases and a finale. His axe, his free hand and the burning clamp on his back each attack on their own, with their own
tells, while colliers re-peg the keys behind the group and feed his fire from the Bailey. The Bowser beat is the
villain's keep over lava with a bridge that drops him into it. Here the keep is the arena, and you bring down the floor
yourself.

What the verb is not: the Drill Abbot's floor is dug for cover, and nothing falls. The Foundry Keeper is lured under a
sluice the arena works for you. Here the group destroys its own arena on purpose. Every bay that drops him is floor
nobody stands on until the chains re-lay it, and he cuts bays too. The lever is a condition, not a device: **a bay with
no key holding it falls**. A key takes damage from anything, so blades, shot, blasts, fire, a Create drill or saw on a
contraption, servants, his own blows and his own burning earth all meet it (#1130). No held use, so it is not a
seventh arena device.

## Concept art

Drawn with ChatGPT through Codex on 2026-12-03 (Ian asked for it). Each prompt is in a text file beside its image in
`docs/art/kaplans-keep/`. These set the look, not the measures: the keep's measures are `KeepPlan`'s and the model's
are the table under Model. **The Kaplan sheet is drawn at 38 blocks** ([#2067](https://github.com/cybersicilian/exilecraft/issues/2067)),
front, side and back, with a 2-block player at his boot for scale.

| | |
| --- | --- |
| ![The approach](../art/kaplans-keep/concept_approach.png) | **The approach.** From the Causeway's mouth: the two colossi, the curtain and gatehouse, and the donjon with its axe banners over the Hearth's lava |
| ![The Great Span](../art/kaplans-keep/concept_span.png) | **The Pit Hall.** The Span's oak bays on their piers, the lavafalls and fire cages, and Kaplan on his feet before Einhar's empty throne |
| ![Kaplan](../art/kaplans-keep/concept_kaplan.png) | **Kaplan's model sheet, at 38 blocks.** Hooded and stooped, with the domed earth clamp in three iron hoops and three smoking vents, and the bearded felling axe |

## Who it is

Kaplan was Einhar's under-woodward: his lieutenant, in a woodward's old sense, the one who held the wood in his stead.
He was also master of the colliers who burned the coppice's rods to charcoal. When the order cut the furnaces down to
a heat that isn't wood's, the colliers left the coppice. They did not go home: Kaplan took them down after the heat,
under the Foundry, under the Nether, to the Core, where a fire never needs a tree. Below, he grew the way a clamp grows
when its colliers feed it, until his hood swung among the fire cages. In the autumn of year 59 the order wrote that it
buried Einhar under his first oak. **The grave is empty** (Ian, 2026-12-03): the woodward went below after his
colliers, and Kaplan serves him still. They hauled the Grove's bell-frame oaks down for the Span and for the throne on
the dais. That throne is Einhar's. Kaplan stands before it and never sits. He fights because nobody passes to his
master.

The voice rule holds: nothing says this. The keep shows it. The Span and the throne are oak, which nothing in the Core
grows. The colliers' clamps still smoke in the Bailey. His colossi carry a felling axe, not a sword. The throne's seat
stands nine blocks high and its back thirty, made for a giant. Kaplan has outgrown it, kneels to it, and has never sat
in it. In the donjon, Einhar's tally goes on past year 59 in his own hand (a lore book, #1944). Where Einhar is now, and
what he has become, stays open.

## Summon and arena

**Kaplan's Keep** stands at the Core's centre (0, 0), the heart of the world, in the **Hearth**: a cavern carved into
the Core's terrain 300 blocks across and 150 high over the lava sea. Built 2026-12-03 in Exile Wilderness: the cavern
and the plinth the keep stands on are the density function `exile_wilderness:hollow` in
`worldgen/noise_settings/core.json`, and the keep is the structure `exile_wilderness:kaplans_keep` (`world/keep/`;
every position is in `KeepPlan`). New Core chunks only: Core ground generated before this keeps its old rock.

| Part | Where (x east, z south, y walk level 0) | What it is, and its part in the fight |
| --- | --- | --- |
| The Causeway | x ±5, z 71 to 143 | An arched bridge, 73 blocks over open lava, from a mouth in the cavern wall |
| The Forecourt | x ±40, z 51 to 70 | **Two colossi of Kaplan**, 38 blocks tall on 15-block pedestals at x ±19, each with a smoking clamp on its back and a felling axe planted before it. Their clamps go out when he falls |
| The curtain and gatehouse | x ±52, z 40 to 50, 36 high | Spiked battlements, an arched gate and two gate towers. **The Hollow seal drops here** |
| The Bailey | x ±46, z 9 to 39 | The colliers' yard. **Its four charcoal clamps send the stokers** (Adds): the fight's far front |
| The inner wall and Pit Gate | z 0 to 8, 44 high | The gate into the Pit Hall. The peggers and stokers come through it |
| The Pit Hall | x ±29, z -1 to -92, walls 56 high | Open to the cavern roof. Lava pours from four niches into the Pit's side gaps, and six fire cages hang on chains over the side gaps at x ±20, y 34, beside his hood |
| The landing | x ±24, z -1 to -4 | The back line, inside the Pit Gate. He never sets foot on it |
| **The Great Span** | x ±15 (31 wide, widened for him), z -5 to -71, over the Pit (x ±24) | **Five oak bays, 11 deep, on four stone piers, 3 deep**, at walk level. Bay 0 is by the landing, bay 4 (the King's Bay) by the dais. The Pit drops 41 blocks to the lava |
| The dais and throne | z -72 to -92 | Four steps up to Einhar's throne. **A player on it is a trespasser** (below) |
| The donjon | x ±30, z -93 to -114, 84 high | Behind the throne. **Its postern lets peggers onto the dais from phase 3**, and its chains re-lay the bays |

**The call.** None. He kneels before the empty throne, head bowed, his axe planted in the King's Bay. The fight starts
when a player steps onto bay 0. **His reveal hides his size until it pulls out** (Ian, 2026-12-04: it "shouldn't show
how big he is compared to the player until the camera zooms out to see him sitting / looming over the player").
`kaplan_reveal` runs 17 beats at 80 bpm (about 13 s, intro bars), anchored at him, facing the players:
- **Beats 0 to 6, three tight shots of him kneeling,** framed so that nothing in them gives his scale: no player, no
  deck, no doorway, nothing but him against the dark. First his clawed fist closed on the haft, seen from below, then
  his left hand hanging over his raised knee, seen from below with its claws against his shin, then the mask in the
  shadow of the brim, slowly pushed in. His kneel loops from the moment he spawns, so these shots must hold at any
  point of it (the preview's `--phase`).
- **Beats 6 to 10, the pull-out:** the camera pulls back from the mask the whole length of the Span, with the field
  of view opening from 0.38 to 1.1. It ends low at the landing's corner on his left, with the players small in the foreground
  before a giant on one knee, looming over them. It is set to the side because a camera right behind the players
  makes them look nearly as big as he is. `tools/textures/boss_drafts/kaplan_reveal_preview.py` draws every shot
  against his current kneel and rise; rerun it when they change.
- **Beat 10, the card:** it stamps **KAPLAN** over *Lieutenant of Einhar*, on that frame.
- **Beat 12, the rise:** when the card's freeze lifts, he rises from his knee to his full height in that shot
  (`KaplanEntity.RISE_TAIL`), and the view cuts back to the players' own eyes as he stands.

He wakes once in his life, so the scene has no short form. 80 bpm is the clock his theme will have to keep.

**Keys.** Each bay is held by four keys: iron pins through its bearers' ends at the bay's corners, at deck level by the
edges. They are fight entities on the bearer ends, shown as iron wedges, cracking in stages. A key's health is 6% of
Kaplan's on-band health, scaled for the group. When a bay's last key goes, the bay **creaks for 50 ticks** (it sags a
pixel, dust falls from its sills, the timbers groan), then falls into the lava and burns. Anyone on it has 50 ticks to
step off.

**How he stands.** He walks the Span's middle and never leaves the Span, the dais or (falling) the Pit. Each foot comes
down on a bay's deck, never on a pier. **Striding**, he straddles a pier, one foot on each bay beside it. Before a heavy
blow he **plants**: he draws his back foot up beside the front one with a thud and dust from that bay's sills (15
ticks), both feet on one bay. His feet are 5 by 6 blocks, with a 5-block gap between them and 8 blocks of deck beside
each, so you can run between his legs or past him along the edge. He strides once every 60 ticks in phase 1, 50 in
phase 2, 40 in phase 3 and 30 in phase 4.

- **Brought low:** a bay falls under **one foot**. That leg plunges through past the knee, the other kneels trailing behind him, he pitches forward onto his
  hand, and his hooded head comes down to the deck before him for 100 ticks. He takes 8% of his health and ×1.5 from
  everything, his mask is in reach of a blade, and he attacks with nothing but his Clamp. Then he hauls the leg out
  (40 ticks) and goes on.
- **The Fall:** a bay falls under **both feet** (he was planted on it, or the second bay drops while he is brought
  low). He goes down with it into the lava, which bursts up the Pit in a column of sparks.
- **Lines.** Weapons wear him down to his phase's line (75%, 50%, 25%, 0) and no further: at the line he is
  **Unbowed** (his mask's eyes burn white, hits only spark) and fights on until he falls. A Fall at the line ends the
  phase. A Fall above it takes 15% of his health (no lower than the line), and he climbs back into the same phase.
  Being brought low never ends a phase.

**The trespasser.** Nobody passes to his master. A player standing on the dais is a trespasser: Kaplan turns his back
on the rest, every actor aims at the trespasser, and he strides back toward the dais (a stride every 15 ticks) until
nobody stands on it or he is on the King's Bay. His tells don't shorten. A group uses it to walk him back over a bay it
has cut, and pays for it with one player under his whole attention.

**The arena rule.**
- **Floor.** The fight floor is the Span, the landing, the dais and the Bailey's yard. Masonry and timber can't be
  broken while he lives. Only keys and the Bailey's clamp hearts break.
- **Placed blocks char.** A block placed on the Span, the dais or over the Pit chars at once and crumbles after 100
  ticks: you can't bridge a fallen bay or build a pillar. Contraptions keep their honest cost. A Create drill on a
  cart, carried in and run at a key, is allowed (creativity), and the rule takes its scaffolding away.
- **Falling.** A player who drops into the Pit lands on its slag crust. The colliers' ash hoist hooks them and hauls
  them back to the landing over 100 ticks (they can't act and can't be hit) for 20% of their health and Burning.
  Falling costs time, never a life.
- **The box and fliers.** The fight's box is the Pit Hall from the lava to the walls' top, y 56. Above it the Core's
  heat haze sets fliers burning in a way that can't be put out until they come down. Below it his Swat answers fliers.
  Every attack aims in 3D.
- **Leash and reset.** If no player is on the fight floor for 600 ticks, he walks back to the throne, kneels, heals to
  his phase's top, and everything is restored by FightBlocks: the bays, the cages, the Bailey's clamps.
- **Hollow seal.** The gatehouse's portcullis drops when the fight starts, sealing the Bailey and the Pit Hall
  together, and lifts on a win or a wipe.

**Never stuck.** During each Climb the donjon's chains run out and re-lay every fallen bay but the one he fell through,
so each phase opens with one gap. At least two bays always stand: a fall that would leave one makes the chains re-lay
the oldest gap as it goes (60 ticks, plainly). The Last Fall always has its King's Bay.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: heavy, through the bays only.** A bay falls when
its keys are cut (the verb) or when his Felling Run tears out a bay with one key left; masonry and timber don't break
otherwise, placed blocks char (the rule above), and the donjon's chains re-lay fallen bays at each Climb. **At rest**
he kneels before the empty throne, head bowed, axe planted, smoke drifting from his mask. **In the fight**, from phase
3, his Ember Wake: his footprints burn for 80 ticks, plainly drawn, 5% a second; don't follow in his steps
(Dissonant's Kiln sets the bays he strides on alight, with real fire; the Span itself is fireproof while the fight is on).

## Model

**Silhouette:** a hooded giant, stooped, a domed charcoal clamp on his back smoking from three vents, and a bearded
felling axe nearly as long as he is tall. **38 blocks tall upright, as his colossi are, 33 stooped, 25 across his
arms, 18 deep with the clamp**; the axe is 33 blocks. More than twice the Ender Dragon's length, and grown past his
master's throne.

**GeckoLib** (Ian allows it for bosses, 2026-11-29), because the fight needs what keyframes do badly: three limbs
acting at once on their own controllers, the clamp shedding in stages by bone visibility, long blended wind-ups, and
the fall, climb, kneel and hang chaining into each other. Boxes only, Box UV. **The rig is built at 19 blocks and drawn
at scale 2**, with the pipeline's 2× skin, so every texel on screen is 1/16 block, as the world's are (vanilla's own
Giant is a scaled rig). Sizes below are in rig pixels (8 to a block on screen).

**How it is made** (2026-12-04, after Ian rejected the first hand-built rig as plain and blocky): ChatGPT drafted the
body from the sheet (`tools/textures/boss_drafts/kaplan_chatgpt_build.py`, briefed by `kaplan_model_prompt.txt`, then
reshaped from a critique of its renders, `kaplan_model_refine_prompt.txt`: sloping hunched shoulders, a peaked hood, a
long veil, elbows, a narrowed waist, heavier fists), 425
layered boxes on the bone names, joints and rest turns the game code and the clips key, with its own checks;
`kaplan_clamp.py` builds the dome and `kaplan_rig.py` the axe and puts the three together. 711 boxes in all.

| Bone | Box (rig px) | Pivot | Notes |
| --- | --- | --- | --- |
| root / hips | 100 x 17 x 50, belt 108 x 14 | 0, 136, 0 | Riveted leather belt, a gilded buckle; a tunic skirt of 14 ragged panels and hem rags (a spring) |
| thigh L/R, shin L/R, foot L/R | 50 x 60 x 46, 46 x 59 x 46, 48 x 13 x 52 | hips ±38 | Iron bands at the knee and shin, leather wraps at the ankle. Bare charred feet on an arched instep, each toe jointed at its root and at its talon (`kaplan_limbs.py`, 2026-12-16): they bear down when he strikes, push off as he walks, hang from a lifted foot and tuck under the foot he kneels on |
| torso | 104 x 33 x 52 under 120 x 41 x 72 | 0, 150, 0 | Stooped 15° forward. A sling strap from his left shoulder to his right hip, a grey rag mantle and cowl over it |
| clamp_base, clamp_mid, clamp_cap | the back of a ball 212 across, 152 high, 72 deep, in 12 stepped slabs | torso pivot, set level, its face at z 14 | Packed earth over the burning stack, turf on its ledges, glowing seams, soot clods; each slab's right half wears the left's skin. **Phase 3 sheds the cap and middle** (the fire shows), **phase 4 the base** |
| hoop_0 to hoop_2 | 8 high, 4 proud, round every face of a slab, rivets every 14 | their layer | Iron bands, each a breakable part, going with their layer |
| vent ×3 | 14 x 18 x 14 | clamp_cap | Smoke and cinders come from here, the smoke his phase's colour |
| fire (shown from phase 3) | 84 x 40 x 54, three tongues, six billets | clamp | Open flame: the glow layer's main part, and phase 4's weak spot |
| upper arm L/R, forearm L/R, hand L/R | 40 x 50 x 40, 44 x 52 x 44, 46 x 24 x 40 | shoulders ±80, 222 | Pauldrons and rag capes (springs), leather wrist wraps. Bare charred hands, four fingers of two joints and a claw that flexes, and a two-joint thumb (`kaplan_limbs.py`): they wrap the haft when shut on it, and splay, claw or clench when free |
| hood | 64 x 60 x 60 with brim and peak | 0, 204, -16 | Sunk between his shoulders; the cowl's rags round it, the fire cage on its chain at the brim's left corner |
| mask | 44 x 34 x 2 | hood | Two ember eye slits and a three-bar vent; breakable, showing his face; a ragged veil hangs under it |
| face (hidden until the mask breaks) | 44 x 34 x 2 | hood | Ash, with ember eyes |
| axe (the haft) | 12 x 264 x 12 | root (held, not hung: see Animations) | Oak, iron-shod and banded, a leather wrap where his left fist holds its foot; its edge glows |
| axe_head, axe_beard | eye 18 x 32 x 20, bit to 54 tall, beard 7 x 22 x 24 | haft | The beard hooks, and breaks. The Felling Stroke's edge bites 33 blocks ahead, at the lane's far end (`kaplan_clips.STRIKE`) |

Each wearing zone gets the pipeline's `<zone>_crack1`, `_crack2` and `_stump` bones. **Texture** 1024 x 1024 rig sheet,
painted as a 2048 x 2048 HD skin, with its `_glowmask` and `_cracks`. **Built of blocks**, as the sheet draws him (Ian,
2026-12-04: "the textures don't look very minecraft"): every face is cut into one-block squares on the model's own
grid, each its own shade of the ramp, the swatch's pattern calm inside them (`skin.blocks`, a look's `"cells": 8`), and
kept plain: no rust specks or stitched outlines. Cloth, rags, leather, hide, claws, clay and earth come from
ChatGPT's second swatch sheet (`tools/textures/boss_drafts/material_swatches_2_raw.png`).
**Palette**, the Core's look: soot black, charcoal grey, clay red-brown (#7A3E22), iron (#5A5F66), oak (#8B6A3E), ember (#FF7A1A). **Glow**
(`AutoGlowingGeoLayer`): the clamp's seams, the mask's eyes and vent, the vents, the axe's edge when raised, wounds,
and the whole fire bone in phase 4. He is flesh under the soot, so his legs and hands wound rather than crack, and
**his wounds weep embers**, not blood.

**Parts** (Monster Expansion's, through `boss/parts/PartedBoss`, posed from the GeckoLib files at the rig's scale):

| Zone | Hits take | Break (share of his health) | What the break does |
| --- | --- | --- | --- |
| body (torso, hips) | ×1 | none | |
| legs (thighs, shins, feet) | ×1 | none | Melee's reach while he stands. Wounds show from afar |
| hand (left) | ×1 | none (3% frees a held player) | In the Last Fall both hands are parts: see there |
| clamp (earth) | ×0.5 while a hoop holds, then ×1 | none | |
| hoop ×3 | ×1 | 3% each | A slab of burning earth falls from that side onto the deck below: 5 x 5, burning 100 ticks, keys within 3 take 50%. Drops a Bellwood billet |
| mask | ×1.5 | 5% | His face takes ×2 from then on. Reachable by shot, by a held player, or by a blade when he is brought low |
| axe beard | ×1 | 4% | No more Bearded Hook, and in the Last Fall his axe can't hook the lip. Drops Kaplan's Beard. Reachable while the axe is stuck in the deck |
| axe head | clang | | Sparks, no damage |
| fire (phase 4) | ×2 | none | |

## Animations

The action controllers are three, one per actor (axe, hand, clamp), over a move controller (idle, walk, plant), so the
hand can close on a player while the axe draws back. Their transitions are 0 and cuts are smoothed by `CutBlend`
(README, step 6).

**The axe is held, not hung** (Ian, 2026-12-04: "It should hold the ax properly, and be dynamic and fluid"). The axe
is a child of his root, not of a hand, and every clip animates it as itself: its path is keyed in sweeping arcs about
the point between his shoulders, or it stands where it was planted or bitten, and each hand on it is solved every frame
(`tools/textures/geo_grip.py`, damped least squares over shoulder, elbow and wrist) so the fist closes round the haft,
the haft running through the hollow of its curled fingers, then baked to one key a frame for the springs to play over.
He chops right-handed: his left fist holds the haft's foot and his right slides along above it, high at the ready, down
to his left as the axe comes over. A one-handed carry (the Fall, the Climb, his death) goes the other way: the arm is
keyed and the axe rides in the fist. His arms are 134 px from shoulder to fist with 160 between the shoulders, so both
fists meet the haft only near his middle: the stroke is raised high before his face (behind his head is the clamp) and
lands with his fists at his chest, lunged in, the haft 26 degrees below level. Then `geo_clear.py` carries axe and arms clear of his
body together, the fists kept on the haft (Ian, 2026-12-16: "Kaplan clips into himself": his forearms had run through
his hood and chest in every overhead swing), so the general clipping pass skips these clips (`bosses.UNCLIP_SKIP`).

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | state IDLE | loop 80 | Breath in the shoulders; the vents puff on the out-breath |
| walk | state WALK | loop, one stride | Heavy, the clamp swaying, each footfall shaking the cages |
| plant | event 70 | 15 | Back foot drawn up beside the front, dust from the sills |
| kneel | mode KNEEL | loop 120 | On his knees leaning on the axe, his left hand over his raised knee: a slow breath, his hood turning to look and the fire cage swinging from it, his claws flexing on the knee. The reveal holds it close up; rise starts from its first frame |
| rise | event 71 | 80 | Reveal: up from his knee before the throne, turns, draws the axe from the King's Bay |
| fell_windup, fell_bite | events 72, 73 | 35, 6 | Axe up over the hood, edge glowing; down into the deck |
| axe_stuck, axe_wrench | state STUCK, event 74 | 60, 20 | Hauling at the haft, one foot braced; it comes free |
| swath | event 75 | 30 + 10 | Axe drawn back low to his right, then swept across ahead |
| hook | event 76 | 25 | The axe turned beard-first and swept in |
| stamp | event 77 | 25 | One foot up high, down |
| felling_run | event 78 | 30 + run | Crouch and roar, then three strides with the axe low |
| cleave | event 79 | 40 | Two-handed overhead, the split running away down the deck |
| grab_reach, grab_hold, grab_throw | events 80, 81, 82 | 30, 60, 15 | The left hand closes, lifts the player to the mask, flings them down |
| palm | event 83 | 25 | The hand rises flat and slams |
| rake | event 84 | 25 + 20 | Fingers splayed on the deck, dragged toward him |
| swat | event 85 | 20 | Hand drawn back and swung through the air |
| cage_wrench, cage_throw | events 86, 87 | 15, 15 | Hand up to a cage, the chain snapping; the throw |
| ember_fan | event 88 | 25 | Hand into the fire on his back, then flung out |
| vent | event 89 | 25 | Hunches; the vents glow, then smoke |
| coal_lob | event 90 | 20 | A vent coughs |
| belch | event 91 | 30 | The clamp heaves, a column of fire from the vents |
| charcoal_rain | event 92 | 30 | Axe into a pier, the clamp's fire roaring up |
| brought_low, haul_out | state LOW, event 93 | 100, 40 | A leg through the floor to the hip, chest and hood down on his hand; heaving out |
| fall | event 94 | 40 | Arms thrown out as the bay goes |
| climb | state CLIMB | 100 | Axe driven into a pier's face, hauling up hand over hand |
| shed | event 95 | 20 | His left hand torn off the haft (phase 2), the clamp's earth sloughing (3), the last of it (4) |
| summons | state SUMMONS | 200 | Turned to the throne, axe planted, down on one knee, head raised |
| last_stand | state LAST | loop | Planted on the King's Bay, axe in the deck, roaring |
| last_hang, let_go | state HANG, event 96 | 200, 20 | Hanging from the dais lip by hands and beard; the grip opening |

## Attacks

Damage is a share of an on-band player's health. Every tell names its ticks.

**Three actors at once.** He is too big to do one thing at a time. **The Axe** (his right arm and his stance) draws
**ember-orange lanes, wedges and footprints** on the deck, with a long draw of breath. **The Hand** (his left, from
phase 2) casts **a black shadow** that darkens as it comes down, with the creak of his fingers. **The Clamp** (his back,
and the open fire in phase 4) speaks in **smoke and coal**: its vents glow and hiss, and its landings are marked as
**smoking grey circles**. Each actor may have one tell in flight, so three at most, and no two share a colour, sound or
shape. The AttackDirector also keeps at most two landings on any one player in 30 ticks, never two on one cell within
20 ticks, a clear cell inside every combination (the way-out check), and 40 ticks' grace after a grab, a throw, a
hook or a knock-up. The Pit's gaps (phases 3 and 4) are a fourth voice, the arena's: they glow before they spout.

**Smoke is the phase.** Colliers read a burn by its smoke, and so can the group: **white** in phase 1 (the stack still
steaming), **yellow** in phase 2 (the burn drawing hot), **thin blue** in phase 3 (nearly done), **none** in phase 4
(the clamp gone, the fire open). **Brown-black** smoke at any time means a stoker got through and he is **Flared**.

**Strings.** The Axe's moves run in strings that branch on your dodge (`BossCombo`): a Swath that sends you under him
is followed by a Stamp, one you outrun by a Felling Stroke down your lane, and a Hook that misses by a Double Fell.
Every link is a whole move with its own tell, admitted by the director, and a string turns to a new player once it
draws blood. No string follows a stuck axe: the stick is always the window.

### Phase 1, Smoulder (100% to 75%)

His clamp is whole, both hands are on the haft, and the axe sticks.

| Actor | Attack | Tell | Effect | Counterplay |
| --- | --- | --- | --- | --- |
| Axe | Felling Stroke | He plants (15); the axe up over his hood, edge glowing; an ember lane 7 wide from his feet to 34 blocks ahead (35) | 45% in the lane. Keys in it take 40%. The axe **sticks for 60 ticks**, then needs 20 to wrench free; he can't step while it is in | Step out sideways. The stick is the window to take a prepared bay's last key |
| Axe | Swath | He plants (15); the axe drawn back low to his right; a half-circle on the deck ahead from 9 to 28 blocks out (30) | 35%, knocked back along the Span, never sideways into a gap | Get under him (inside 9), past 28, or behind him |
| Axe | Stamp | A foot lifts high; its 5 x 6 shadow darkens on the deck; dust pours from that bay's sills (25) | 50% under the foot; everyone else on that bay thrown up 2 blocks, 10% | Out of the footprint, and off the bay or jump as it lands. Under him is not safe from this |
| Clamp | Vent | The vents glow white and hiss (25) | White smoke rolls out in a ring 6 to 18 blocks from his feet: Blindness 3 s, 10% | Inside 6 or beyond 18 |
| Clamp | Coal Lob | A vent coughs (20); a circle of radius 4 under the farthest player; the coal flies 30 | 25%; the spot burns 100 ticks; keys within 2 take 30% | Leave the circle, or let it land by a key you want gone |

What phase 1 teaches: under him is safe from the Swath and the Vent, never from the Stamp; his own blows cut keys; and a
planted Stroke over a bay with one key left is a Fall waiting to happen.

**The first Climb (at 75%).** He falls, and sixty ticks later climbs a pier on his axe (100 ticks, untargetable). On
the dais he tears his left hand off the haft's foot and closes it into a fist. From here the Hand acts on its own. The
smoke turns yellow.

### Phase 2, Draw (75% to 50%)

Three actors. Peggers come through the Pit Gate, and stokers come from the Bailey (Adds).

| Actor | Attack | Tell | Effect | Counterplay |
| --- | --- | --- | --- | --- |
| Axe | Double Fell | As the Stroke, twice: the second lane follows the nearest player, 40 ticks after the first | 45% each. Only the second sticks | Dodge the first, read the second |
| Axe | Bearded Hook | The axe turned beard-first; a 90° cone 12 long ahead (25) | Hooks the first player in the cone to his feet: 15%, Slowness 1 s, then 40 ticks' grace | Leave the cone, or take it on a shield. Break the beard and it is gone |
| Axe | Swath, Stamp | As phase 1 | | |
| Hand | Grab | His hand's shadow, radius 3, settles on one player within 24 and darkens; his fingers creak (30) | He seizes them, lifts them to his mask and holds them 60 ticks, then throws them onto a clear cell of the deck: 30%, then grace. Held, they can strike the mask (×1.5, ×2 on his face) | Leave the shadow before it closes. Free a friend with 3% of his health to the hand: they drop to the deck for 5% |
| Hand | Palm | The hand rises flat; its 7 x 7 shadow on the deck (25) | 40%. Keys under it take 25% | Leave the shadow, or bait it onto a key you want gone |
| Hand | Rake | Fingers splayed on the deck 24 out; four lines, 1 wide, drawn toward him, 3 apart (25) | Dragged along a line: 20% and pulled 8 blocks toward him | Stand between the fingers |
| Clamp | Vent | As phase 1, in yellow: also 5% a second while you stand in it | | |
| Clamp | Coal Lob | Two coals at the two farthest players | | |
| Clamp | Belch | The vents roar yellow (30); a column of fire goes up from the clamp, and four circles of radius 3 are marked across the Span at once | Cinders land 40 ticks after the column: 25% each | Stand clear of the circles |

**Stoked.** A stoker that reaches his foot is scooped up and tipped into the clamp. The smoke goes brown-black for 300
ticks (**Flared**): every Clamp attack in that time throws twice as much (four coals, eight Belch circles). Tells keep
their length.

**The second Climb (at 50%).** The clamp's earth sloughs off as he climbs. Any hoop still on bursts, and its slab lands
on the pier he climbs. The smoke turns thin and blue, fire shows through the cracks, and from now on the Pit's gaps
spout.

### Phase 3, Flare (50% to 25%)

He moves faster, his footsteps burn, the hall's fire becomes his to throw, and peggers come from both ends.

| Actor | Attack | Tell | Effect | Counterplay |
| --- | --- | --- | --- | --- |
| Axe | Felling Run | Crouch and roar (30); his next three footfalls drawn as footprints down the Span, with a lane 7 wide between them | Footprints 50%; the lane 30% and a throw aside onto the deck. **A footfall on a bay with one key left tears it out**: the bay drops at once and he is brought low, or falls if it is the third footfall (he plants on it) | Step out of the lane. Leave one key on a bay in his path |
| Axe | Double Fell, Bearded Hook | As phase 2 | | |
| Hand | Cage Throw | He reaches up to the nearest fire cage and its chain snaps; a circle of radius 5 under the farthest player (30) | 35%; the coals burn 100 ticks; keys within 3 take 30%. Six cages in all, and the Hall darkens as they go | Leave the circle, or steer it onto a key |
| Hand | Swat | Anyone more than 8 above the deck within 24 of him: the hand drawn back (20) | 30% and knocked down to the deck | Come down |
| Hand | Grab, Palm | As phase 2 | | |
| Clamp | Belch; Coal Lob | As phase 2; three coals | | |
| Arena | Lava Spout | The lava in an open gap brightens and roars (30) | A sheet of lava up the gap to deck height + 12 for 20 ticks; a strip 2 wide along both of the gap's deck edges: 25% and Burning | Step back from the gap's edge |
| Passive | Ember Wake | His footprints burn for 80 ticks, plainly drawn | 5% a second | Don't follow in his steps |

### Phase 4, Blaze (25% to 0)

The last of the clamp tears away at the third Climb. The fire on his back burns in the open: he takes ×1.25 from
everything and ×2 on the fire itself, and he is at his fastest.

| Actor | Attack | Tell | Effect | Counterplay |
| --- | --- | --- | --- | --- |
| Axe | Cleave | He plants; the axe goes up two-handed; a lane 7 wide down the Span's middle from his feet to its far end (40) | The bite splits the deck's middle planks all the way: 50%. No keys lie on it | Go to the edges. No Lava Spout lands within 20 ticks of it |
| Axe | Felling Run, Bearded Hook | As phase 3 | | |
| Hand | Ember Fan | His hand plunges into the fire on his back (25); a 60° cone 20 long ahead | 30% and Burning | Under him or out of the cone |
| Hand | Grab, Palm, Cage Throw | As before, while cages last | | |
| Fire | Charcoal Rain | The axe into a pier, the pier glowing; the fire roars up; six circles of radius 3 across the Span (30) | Coals fall in the circles over 40 ticks, 25% each. A pier and the landing are always left clear | Read the circles |
| Fire | Belch | As before, eight circles when Flared | | |
| Arena | Lava Spout, Ember Wake | As phase 3 | | |

**The Summons** (phase 4, every 90 s). He turns to the throne, plants the axe in the deck and goes down on one knee
facing it. The ten iron bands on the throne's back light one by one over 200 ticks, with a low hum that rises. While he
kneels, the Axe and the Hand are still; only the fire rains. He is planted, so a bay ready under him is a Fall. **Three
ways break it:** bring him low or drop him; stand on the dais, so he rises on the trespasser; or deal 6% of his health
to his head (mask or face). If the tenth band lights, the keep answers: the donjon's chains run out over 100 ticks and
re-lay every fallen bay, every key re-pegged whole. Nothing else answers. It costs the group its prepared floor, never
a life.

## The memorable moment

**The Last Fall.** At 0 he is Unbowed and won't go down to weapons. He walks to the King's Bay (re-laid by the chains
if it is gone), drives his axe into its deck and stands planted, facing the gate. He won't step off it. He throws
everything from there: Charcoal Rain without pause, Double Fells down the Span, the Grab and Palm and Ember Fan for
anyone close. The King's Bay's four keys have double health, two by the pier in front of him and two by the dais behind
him. Whoever cuts at the dais is a trespasser, and he turns on them, so the group splits and takes turns being the one
he faces while the other side cuts.

When the last key goes, the bay creaks, he roars, and it drops. He falls, and catches the dais lip: both hands on its
edge, and the axe's beard hooked over it if the beard is whole. **He hangs (200 ticks)**, his hood and shoulders above
the lip and the fire on his back roaring up the gap behind him, throwing cinders onto the dais in marked circles. He
hauls: every 40 ticks the lip's front row crumbles and his hands move in toward the throne. His hands are parts now,
each needing 4% of his on-band health. Break both and he lets go. A whole beard holds him on: then the beard must be
broken too, or the hang runs out. If the hang runs out, he hauls himself onto the dais, the chains re-lay the King's
Bay with fresh keys, and the Last Fall starts again.

When he lets go, he falls into the Core's heart. The lava climbs the Pit in a column and falls back. Einhar's empty
throne cracks and topples after him. The lavafalls stop, the cages gutter out, the Hall goes dark but for the lava, and
on the way out the colossi's clamps have stopped smoking.

Built from ArenaScene (the stand, the hang and the fall), FightBlocks (the lip's rows, and the throne's blocks as
falling blocks, which stay fallen after a first kill) and the keep's own fire (the lavafall sources, the cage fires and
the colossi's smoking campfires put out).

## Difficulty and fairness

**What each phase asks at once.** Every phase adds a channel to read and a job to cover, and keeps the ones before it.

| Phase | Dodge | Cut (the verb) | Hold the back | Break | Lure |
| --- | --- | --- | --- | --- | --- |
| 1 | Axe lanes and the Swath's half-circle; the Stamp's footprint; white smoke and coal circles | Prepare a bay; take its last key in the Stroke's stick | | The hoops: their slabs cut keys | A trespasser walks him back |
| 2 | Plus the Hand's shadows (Grab, Palm, Rake) and the Belch | Plus: bring him low, then drop the second bay | Peggers at the landing; stokers on the Span; a runner to the Bailey's clamps | Plus the beard, while the axe sticks | |
| 3 | Plus the Run's footprints, thrown cages, gap Spouts, the Ember Wake | Plus: one key left in his Run's path | Plus peggers from the donjon, behind the dais | Plus the mask, when he is low | |
| 4 | Plus Cleave, Ember Fan, Charcoal Rain | A bay ready for every Summons | As phase 3 | The fire, ×2 | A trespasser breaks the Summons |

- **A first attempt** chips him to 75% and finds he won't go further. Groups learn the Stroke's stick by accident and
  the Stamp the hard way. Most wipes come in phase 2: a Grab while the Double Fell's second lane is down, Flared Belches
  because nobody watched the Bailey, and peggers re-pegging a prepared bay. Most first deaths are standing in a lane or
  following his Ember Wake.
- **Mastery:** cut three keys of a bay ahead of him, bait the planted Stroke onto it, and take the last key within 20
  ticks of the bite; the bay falls (50) before he frees the axe (60 + 20). Bring him low mid-stride, then drop the other
  bay for a Fall. Break the beard early, so the hang is short. Send one runner to the Bailey in phase 2, and keep a bay
  ready for every Summons. A skilled group loses six bays all fight and finishes in ten minutes.
- **Every death is yours.** Every lane, wedge, footprint, shadow and circle is drawn on the deck before it lands, in
  its actor's own colour and sound. A fall costs time, not a life. The Summons costs floor, not a life. Fire and lava
  never reach the floor unannounced: coals land only in marked circles, a pier always stays clear, and a held player is
  always thrown onto a clear cell.
- **The hardest combination** is phase 4's Cleave down the middle with a Lava Spout at a gap's edges and Charcoal Rain
  across the Span. Way out: the Cleave's lane is drawn 40 ticks ahead and a Spout's glow 30; the director never lands
  them within 20 ticks of each other, and the Rain never covers the clear pier, so the pier's edge cells away from any
  gap are always free of all three.
- **Group size.** Alone: keys and clamp hearts scale down, at most two colliers, and a held player frees themself on
  the mask. In the Last Fall the soloist cuts in front, then trespasses to cut behind. For eight: keys and clamp hearts
  scale up, at most eight colliers, and the Palm's shadow grows to 8 x 8. He still has one free hand, so the Grab
  holds one player at a time.

## Adds

**Colliers** (phase 2 on): soot-black workers, 1.8 blocks, leather aprons (a small HierarchicalModel, two jobs on one
model). At most four alive for four players (two alone, eight for eight). They have 10% of a player's health in hits,
don't attack, and fall into the Pit like anyone else.

- **Peggers** carry iron mallets. They come in pairs through the Pit Gate every 60 s, and from phase 3 also through
  the donjon's postern onto the dais. Each walks to the nearest bay missing a key and hammers one back in over 60
  ticks, with a loud, plain mallet ring.
- **Stokers** carry a basket of charcoal on their backs, glowing through the weave. Each walks from the Bailey, through
  the Pit Gate and along the Span to his feet, and Flares him if it gets there. Killed on a bay, its basket spills
  burning coal (3 x 3, 60 ticks; keys within 2 take 30%), one more way to cut a key.
- **The Bailey's four clamps** send the stokers, each one every 120 s (staggered: one every 30 s while all four burn).
  Each has a **clamp heart**, a glowing fight entity under its turf with 3% of Kaplan's health (group-scaled). Break it
  and the clamp collapses into ash and sends no more this fight. The Bailey is 40 blocks from the Span: a runner there
  is a player not cutting keys, and that is the trade.

In Hollow the colliers come from phase 1.

## Resonance modes

- **Dissonant** changes phase 4 with **the Kiln**: his Ember Wake sets the bays he strides on alight, and a burning bay
  loses a key every 10 s unless someone beats the fire out (breaks its fire blocks). The Summons comes every 60 s. The
  group chooses which floor to save. Modifier drop: **Smoulder** (Tinkers, Dissonant only): hits on a burning target
  stack; at five stacks its fire can't be put out for 5 s.
  **The fire is real, and the Span is fireproof during the fight** (Ian, 2026-12-13, #3485): six fire blocks stand on
  the burning bay's deck and hurt as fire does, and while his fight is on no fire on the fight floor spreads, burns
  timber or burns out. A fire block breaks at a touch, the one thing the arena rule lets a player break. A reset or
  his death puts the fires out. The Kiln never burns a key out of the King's Bay while it is pinned for the Last Fall.
- **Hollow** counter: cut a bay ahead of him twice and he reads it. From then on he won't stride or plant on a bay with
  fewer than two keys. The answer is to take two keys in one window (the Stroke's stick, a brought-low, a Summons):
  more hands at once, not one key at a time.

## Drops

| | First kill (one per player present) | Repeat |
| --- | --- | --- |
| Core | None: Act 10's gates are the Reach keys (as the Hollow Star has none) | None |
| Material | **Bellwood**, charred bell-frame oak (Tinkers handle and binding). Its one role is **Unpinning**: double damage to keys, weak points, linked shields and a boss's breakable parts. It takes out what holds. Each broken hoop drops a billet more | 1 to 2, and the hoops' billets |
| Trophy | **Kaplan's Beard**, the axe's bearded edge (trophy part) | 25%, or certain if the beard was broken that fight |
| Relic | **Fellshot** (barrel, built #3133, `RELICS` in `gen_gun_forms.py`): steady fire bites deeper (x1.6 damage and through one target after four shots in two seconds); it kicks harder always. "Cut what holds him." Double damage to a held thing stays Bellwood's Unpinning alone | 35%, as every relic (the relic loot modifier) | 35% |
| Modifier | **Smoulder** crystal, Dissonant and Hollow only: one, on the first such kill in a world | Dissonant and Hollow only, 20% |
| Gems | 1 to 2 perfect Apotheosis gems (`entities/kaplan_gems`, #3133) | 1 to 2 perfect |
| Beads | 4 to 8 diamond beads, named in his table (Ian, 2026-12-13: "we ditched coins. We're on beads") | 4 to 8 diamond beads |

**He comes back** (Ian, by card). Seven days after a kill the lavafalls run again, the colliers have re-laid the Span
and relit the colossi's clamps, and he kneels again. The throne stays fallen after the first kill, and he kneels before
its stump.

## Sound

Wired (#2200): every sound of his reveal and fight is one of his own events under `exile_frontier:entity.kaplan.*`,
each still standing in for one vanilla sound in `sounds.json` (marked "Stand-in") until its own `.ogg` is made. The
reveal: `vent_cough`, `breath` (the vent's draw), `grip`, `fingers`, `vent` (its hiss), `cage_chain`, `stamp` (the
card, beat 10), `plant` (his foot, beat 16). The fight: `rise`, `climb`, `stride`, `low`, `plunge`, `lava_splash`,
`clank` (unbowed), `axe_windup`, `axe_bite`, `cleave`, `axe_wrench`, `hit`, `part_break`, `roar`, `slab_fall`,
`slab_crumble`, and the Span's `bay_creak`, `bay_fall`, `bay_crash`, `hoist`, `bay_set`, `key_crack`, `key_pull`. His
theme is B24 (`docs/music.md`), 80 bpm, pushed from the reveal's first frame (`KaplanEntity.musicTrack`). The list
below is the full design; the names above are what is in.

Kaplan: `kaplan.breath` (a bellows rumble, idle), `kaplan.stride` (a footfall that shakes the cage chains),
`kaplan.plant`, `kaplan.roar`, `kaplan.axe_windup` (a long draw of breath), `kaplan.axe_bite` (an axe into green oak),
`kaplan.axe_wrench`, `kaplan.swath` (the haft's creak, then a rush of air), `kaplan.hook`, `kaplan.cleave` (the bite
and a split running away down the planks), `kaplan.fingers` (the hand's creak, every Hand tell), `kaplan.grab`,
`kaplan.palm`, `kaplan.rake` (nails on oak), `kaplan.cage_snap` (chain links parting), `kaplan.vent` (hiss and cough),
`kaplan.coal_lob`, `kaplan.coal_land`, `kaplan.belch` (a furnace door thrown open), `kaplan.flared` (a deep cough,
brown smoke), `kaplan.low` (timber, then a grunt as the hood hits the deck), `kaplan.climb` (iron in stone, a grunt
each pull), `kaplan.summons` (a hum rising with each band), `kaplan.hang` (stone grinding under his fingers),
`kaplan.last_fall` (a roar into a long rumble). Keep: `keep.key_crack`, `keep.bay_creak` (timber groaning, 50 ticks),
`keep.bay_fall` (a crash, then lava hissing), `keep.chains` (the donjon's chains running out), `keep.spout` (the gap's
roar), `keep.hoist` (chain and winch), `collier.mallet` (a ringing peg), `collier.basket` (coals shifting). The Hall's
ambience is the lavafalls and the cages' fire, and it thins as the cages go.

## Build plan

**Built (Exile Wilderness, 2026-12-03):** the Hearth (`world/noise/Hollow`, the Core's noise settings), the keep
(`world/keep/`: `KaplansKeep` structure and piece, `KeepPlan` positions, `KeepWards` approach and walls, `KeepHall`
Span, throne and donjon, `KeepColossus`), the structure set at the Core's centre, and `KeepPlanTest` (the terrain's
plinth is the keep's). Not yet seen in a client ([#1943](https://github.com/cybersicilian/exilecraft/issues/1943)).
**Built, the keep's life (2026-12-09, [#1944](https://github.com/cybersicilian/exilecraft/issues/1944)):** the
garrison (Exile Frontier `boss/kaplan/CollierEntity`, drawn by the look kit, and `KeepGarrison`: two colliers at
each Bailey clamp, back from the sheds only while no player is within 24 blocks, turning on anyone inside the
gate); the postern (`KeepHall`, `KeepPlan.POSTERN_X`: 3 wide and 4 high through the donjon's south face at x 20,
east of the throne's steps); Einhar's tally, continued (`exile_core:einhar_tally_continued`, on a lectern inside
the postern between two braziers); the Causeway's spits (`CausewaySpits`, `KeepPlan.SPITS`: four vents 3 blocks
out from the parapets, 20 ticks of bubbling, then 30 of jet to 6 above the deck, spattering 4 blocks across it,
rippling along every 120 ticks); and the keep's name (`landmarks/adopted.json`: "Kaplan's Keep" on the location
tag and in the Ledger's Places).

**Built, the fight's slice 1 (Exile Frontier `boss/kaplan/`, 2026-12-03, #1942):** the floor and the verb.
- `KaplanEntity` (`exile_frontier:kaplan`): he kneels on the King's Bay until a player steps onto the Span or strikes
  him. He has four phases, and weapons stop at each line (Unbowed).
  - **Brought low:** 100 ticks, 8%, ×1.5 taken, then 40 ticks to haul out onto the standing bay.
  - **The Fall:** at the line it ends the phase, and at the last line the fight. Above the line it costs 15% down to the line. He spends 60 ticks in the lava, then a 100-tick Climb back onto the northmost standing bays.
  - **The leash reset:** after 600 ticks with nobody on the floor, he kneels again, healed to his phase's top, and the Span is made whole. A win restores the Span too.
- `KaplanStride`: footfalls down the Span's middle, straddling or planted. A foot never comes down on a gap.
- `KaplanAxe`: the Felling Stroke, through the AttackDirector. Keys in its lane take 40%, and the axe sticks for 80 ticks.
- `SpanKey` (`exile_frontier:span_key`): 20 keys, each worth 6% of his health, cracking in 3 stages. Any source hurts them while the fight is on.
- `SpanBays`: the creak (50 ticks), the fall, the Climb's re-lay of all gaps but the one he fell through, never fewer than two bays, and the reset.
- `KaplanArena`: the keep's numbers, copied from `KeepPlan`.
- The shared `boss/FightBlocks`: a box of blocks noted, cleared and restored, and saved as a palette.
- His floor particles: `boss_particles/kaplan.json` (ember, sawdust, char flake, iron chip, lava spark).
- `KaplanGameTest`: the six floor rules below.

A summoned Kaplan takes the spot he stands on as the middle of the King's Bay; the keep seats him itself since slice 3.

**Built, the fight's slice 2 (2026-12-13, #1942, not compiled; its GameTests were never run):**
- `KaplanHand`: the second actor, from phase 2, one black-shadow tell at a time. **Palm** (7 x 7, 25 ticks, 40%, keys
  under it 25%), **Rake** (four lines 3 apart, 24 out, 20% and dragged his way), **Swat** from phase 3 (anyone 8 above
  the deck within 24: 20 ticks, 30%, knocked down; it rides on the flier, so coming down dodges it) and **Ember Fan**
  in phase 4 (60° cone 20 long, 30% and Burning; under him is safe).
- **The trespasser:** `KaplanArena.dais()`. A player on the dais becomes his target for the Axe and the Hand, and he
  strides toward the King's Bay every 15 ticks.
- `KaplanSummons`: phase 4, every 1800 ticks. He plants toward the throne for 200 ticks while ten bands light, the Axe
  and the Hand still. Brought low or dropped, a trespasser, or 6% of his health from head height breaks it; unbroken,
  100 ticks later the Span is whole again with every key re-pegged.
- `AshHoist`: a player 24 under the deck in the Pit is hauled to the landing over 100 ticks, unhittable and unable to
  act, for 20% and Burning.
- `KaplanGameTest`: a trespasser turns him; the hoist returns a fallen player; the Summons breaks on a trespasser and
  its answer re-lays the Span; the Hand's shapes.

**Built, the fight's slice 3 (2026-12-13, #1942, not compiled; its GameTests were never run):** the rest of the fight.
- **Three actors and the arena, one slot each.** `AttackDirector.admit(actor, target, now, tell)`: one tell in flight
  per actor (Axe, Hand, Clamp, arena), and no third landing on one player inside 30 ticks. `KaplanActors` holds the
  four, the players on the floor and the charred blocks; `KaplanTells` schedules the Hand's, the Clamp's and the
  arena's tells, so they don't hold his facing as a windup does.
- `KaplanAxe`, a `BossCombo.Dancer`: Felling Stroke, **Swath**, **Stamp**, **Double Fell** (second lane 40 ticks),
  **Bearded Hook**, the **Felling Run** (planned footfalls, each tearing out a bay that has lost a key) and the
  **Cleave**. The Hollow counter: after two bays cut ahead of him, he steps wide of the next (`SpanBays.wary`).
- `KaplanHand`: the **Grab** on the shared `boss/Hold` (30-tick tell, 60-tick hold, 3% of his health on the `hold`
  zone frees the held; alone, the held frees itself) and the **Cage Throw** (`KaplanCages`: the six fire cages, each
  thrown once, a 5-block burn for 100 ticks, keys within 3 take 30%). The Palm grows for eight players.
- `KaplanClamp`: Vent, Coal Lob, Belch and Charcoal Rain from the pier clamps, doubled while Flared; `KaplanEmbers`
  keeps the coal and ember patches. **Stoked:** `KaplanAdds` sends stokers; one that reaches his feet stokes him.
- `GapSpouts`: lava spouts up through the gaps, each scalding a player once. The **Ember Wake** follows his footfalls
  from phase 3.
- **Peggers and stokers** are `CollierEntity` jobs (`Job`): a pegger hammers 60 ticks and re-pegs the nearest missing
  key (`SpanBays.repeg`); a stoker carries coal to his feet. `BaileyClamp` (`exile_frontier:bailey_clamp`) is a
  Bailey clamp's heart: breaking it ends that clamp's colliers for the fight.
- **Placed blocks char** (`KaplanChar`): a block a player places on the fight's floor crumbles after 100 ticks, and
  the keep's own blocks do not break while he lives.
- **The Last Fall** (`KaplanLastFall`, scene `exile/scenes/kaplan_fall.json`): at the last line he walks to the King's
  Bay; dropped there, he hangs from the dais lip for 200 ticks while its rows crumble, 4% of his health on a grip
  lets a hand go, and both hands gone he falls. Unbroken, he hauls himself up. The throne's back topples in the
  death beat.
- **The keep seats him** (`KeepSeat`, saved with the Core): he kneels on the King's Bay of the keep at the Core's
  centre when its chunks load; after a kill the keep's fires go out (`KeepFires`) and he is seated again 7 days later.
- **Resonance:** Hollow sends colliers from phase 1 and wakes the counter above; Dissonant runs the Summons every
  1200 ticks.
- **The Kiln** (`KaplanKiln`, Ian 2026-12-13; not compiled): in Dissonant and Hollow, from phase 4, a footfall sets
  its bay alight (six `minecraft:fire` on the deck); every 200 ticks a burning bay loses its first standing key
  (`SpanBays.burnKey`) until none of its fires is left. `FireBlockMixin` holds every fire tick on the fight floor
  while the fight is on (`KaplanKiln.fireproof`); with the mixin missing the Kiln goes dark within 60 ticks.
  The Burnt mod burns by its own blocks, not by fire ticks, and with `vanilla_burn` on it swapped the Kiln's fires for
  `burnt:firestarter` the tick they were lit: `BurntOnKaplansFloorMixin` refuses every `setBlock` to a `burnt:` block
  on the fight floor while the fight is on (`KaplanKiln.keptFromBurnt`; not compiled).
  `KaplanChar.onBreak` lets a fire block be broken. His death sets `boss/kaplan/dissonant`, and `kaplan.json` pays
  the **Smoulder** crystal (`exile_tinkers:smoulder`, `SmoulderModifier`) on the first Dissonant kill and 20% after.
  `KaplanGameTest.theKilnBurnsABaysKeysUntilItsFiresAreBeatenOut`, and a Kaplan row in `DissonantDropsGameTest`.
- `KaplanGameTest`: seven more (actor slots and the landings cap, the Bailey hearts, the reset, the Summons lenses,
  the Last Fall, the char rule, the peggers).

**Art owed:** Smoulder's icon, the pegger's mallet and the stoker's basket (the
stoker carries a magma block for now), the clamp heart's model, the hoist's hook, and the clips for the Summons'
knee, the last stand, the hang and each hand letting go; his attacks reuse existing sound events. The head lens reads
the blow's height, not the mask's own hitbox.

**His look ([#2067](https://github.com/cybersicilian/exilecraft/issues/2067))** follows the README's GeckoLib pipeline:
the concept sheet redrawn at 38 blocks, the draft, a rig script, materials, choreography and effects for the three
action controllers, bespoke particles (`boss_particles/kaplan.json`: ember, coal, cinder, ash, char flake, lava spark,
and the four smokes, white, yellow, blue and brown-black), cracks and ember wounds. `BossGeoRenderer` draws him at
scale 2 with a culling box that holds the axe's reach, so he doesn't vanish at the screen's edge.

**Built, the look's first slice (2026-12-03, #2067):** the sheet at 38 blocks; `tools/textures/boss_drafts/kaplan_rig.py`
(the rig, materials, springs and effects) and `kaplan_clips.py` (idle, walk, plant, fell, axe_stuck, axe_wrench, kneel,
rise, low and haul each side, fall, climb, death, timed to the server's ticks, the axe held as above since 2026-12-04;
the Felling Stroke's edge lands 33 blocks out, under a block into the deck, and stays there while he hauls and wrenches
it free); his skin, glowmask and cracks in Exile
Frontier's assets by `bosses.py`. In Exile Frontier: `KaplanGeoModel` (the clamp shed by phase, and on his feet each
leg solved in two bones to where `KaplanStride` has its foot, the hips lowered for a wide straddle) and `KaplanBody`
(a "move" controller by mode and an "action" controller cued by entity events 70 to 74 and his death). The stand-in
renderer is gone. Not yet seen in a client. His smokes, coal, cinders and ash (2026-12-04): the vents breathe smoke
on his out-breaths and steps, white in the clips and his phase's colour as it is thrown (`KaplanEntity.fxSwap`, through
Exile Frontier's `FxSwap`); cinders stream off the edge as it comes down. His parts (2026-12-08, `KaplanParts`, compiled
not yet; `KaplanEntity` is a `PartedBoss` at the rig's scale 2): the table above as hitboxes on his bones, each clamp
layer half damage while its own hoop holds, a hoop's slab falling marked onto the deck (players under it set burning
100 ticks, keys within 3 cut 50%), the layers and hoops shed quietly with phases 3 and 4, the fire banked (×0.5) until
phase 4 and ×2 after, the mask over a ×2 face, the beard breaking, the axe head a clang; the server poses the hitboxes
on each action cue. His legs on his feet are one solve for the model and the server (`KaplanLegs`, #2836): the
thigh and shin hitboxes stand on the legs as drawn to the stride's feet, and the rest of him is lowered with the
root when a wide straddle lowers it (the clip's own small move of his hips is left out on the server).
His other clips (2026-12-09, #2202, `kaplan_moves.py`, baked not yet): the Axe's Swath, Hook, Stamp, Felling Run and
Cleave, and from phase 2 the one-handed `fell_one` and `swath_one` (his right fist alone near the haft's foot); the
Hand's shed, Grab (reach, hold, throw), Palm, Rake, Swat, cage wrench and throw and Ember Fan, and `hand_rest`, his
left fist at his hip whenever the hand is idle on his feet from phase 2; the Clamp's Vent, Coal Lob, Belch and Charcoal
Rain. `KaplanBody` plays them on three action controllers (axe, hand, clamp, in that order over "move"); each actor's
clips key only its own bones, and the Hand's and Clamp's play on the hitboxes' own tracks. The shed is cued at the
first Climb. Flared (`KaplanSmoke`, entity event 97, 300 ticks) turns the smoke brown-black at any phase; the stokers
that call it and the doubled Clamp throws come with their slice (#1942), as do the cues for events 75 to 92. Still to
come: the state clips (summons, last_stand, last_hang, let_go), whose modes the fight hasn't yet; the Hand's hold, the
Bearded Hook and the Last Fall's hands with their slices (#1942). His parts' drops (#2835, `KaplanDrops`): a hoop
broken by blows drops a Bellwood billet and the beard Kaplan's Beard, laid on the deck of the standing bay nearest
under the break (else the landing), never into the Pit; a hoop shed with its layer drops nothing. Both are plain
items with stand-in icons until Bellwood is a Tinkers material and the Beard a trophy part.

**The fight (Exile Frontier, `boss/kaplan/`, [#1942](https://github.com/cybersicilian/exilecraft/issues/1942)), split
in small classes:**
- `KaplanEntity` on FrontierBoss and PartedBoss: phases with lines only a Fall crosses (Unbowed), the reveal, the
  parts table above.
- `KaplanStride`: his walk down the Span's axis by footfalls, not pathfinding (nothing that size can path): strides,
  the plant, which bay each foot is on, brought low and the Fall, the trespasser's pull.
- `KaplanActors`: each phase's rotation per actor, each asking the AttackDirector for its slot.
- `KaplanSummons`, `KaplanClimb` and `KaplanLastFall` as ArenaScenes.
- `SpanKey`: a linked weak point (the Linked adds and weak points primitive), 20 of them, health group-scaled, damaged
  by any source, fire and his own blows included.
- `SpanBays`: each bay as FightBlocks. It falls as falling blocks after the creak, is restored on reset, and is
  re-laid at the Climb, the never-stuck rule and the Summons' answer. The first consumer of FightBlocks' template
  snapshot and restore. `GapSpouts` beside it.
- `AshHoist` (the fall catch, from BossArena), `CollierEntity` (two jobs), `BaileyClamp` (a linked weak point in each
  of the Bailey's clamps), the char rule for placed blocks (BossArena's placed-block policy).
- **The Span's positions:** Frontier doesn't depend on Exile Wilderness. Copy the Span's, the cages' and the Bailey
  clamps' numbers into `KaplanArena`, and add a GameTest in the Core that checks them against the built keep's blocks.

**Shared primitives this grows** (README § Shared boss primitives): the **AttackDirector** gets actors, one tell slot
each and a per-player landing cap across them (the Hollow Star's rays, the Wyrm's head and tail and the Cannon
Walker's guns can use it); **Hold** (the Grab: a capped hold, freed by damage to a part, then grace) gets its first
consumer; **BossArena** gets a seal gate apart from the fight floor (the gatehouse); **PartedBoss** reads a rig's
render scale (`BedrockRig`), so parts follow a scale-2 model.

**GameTests:** a bay falls 50 ticks after its last key; one foot's bay brings him low, both feet's make a Fall; a Fall
at the line ends the phase, above it takes 15% and stops at the line; the Climb re-lays all but one bay; never fewer
than two bays; the hoist returns a fallen player; a trespasser turns him; the Summons breaks on each of its three
lenses and its answer re-lays the Span; a broken Bailey heart sends no more stokers; at most one tell per actor and two
landings per player in 30 ticks; a leash reset restores the Span, the cages and the clamps.

Also: the reveal scene (`data/exile_frontier/exile/scenes/kaplan_reveal.json`), the bestiary page (a scholarly
account, `docs/bestiary.md`), the ledger row in `bosses.csv`, the Reckoning Board row once the entity is registered,
the relic row in `gen_gun_forms.py`.

## Open questions

Settled by Ian's card, 2026-12-03 (docs/progression/DESIGN-CALLS.md, the Kaplan section): Einhar's grave is empty;
Kaplan is a fifth Act 10 front, optional to the Hollow Star; the fire relights seven days after a kill. **He is as big
as his colossi** (38 blocks: Ian, asked his size, chose his statues'), so the Span was widened to 31 and the cages hung
at his hood. Defaults taken for Ian's second word the same day are recorded there too.

Still open:

1. **The Bailey as a second front.** Taken: the stokers come from the Bailey's four clamps, and a runner can break them.
   Or the fight stays in the Pit Hall, with stokers on a timer from the Pit Gate.
2. **Where Einhar is now**, and whether the group ever meets him. Kaplan is the Core's last fight, so Einhar is not
   fought there. He could stay unseen (the tally, the throne and the Summons that nothing answers are all of him), or
   appear in a later plan.
