# The Foundry Keeper

**Rung / act / level band:** rung 4, Act 4, levels 28-36 (boss level 34). **Fight:** 2.5 to 3 minutes, 2 phases
(3 in Dissonant). **Status:** built (`boss/FoundryKeeperEntity.java`, `boss/CastCopyProjectile.java`, `foundry/`),
drawn on GeckoLib since 2026-12-03 (#1967), redrawn as the caster for #2045 (see "As built" under Model).
**Signature verb:** quench it: read its heat, and when it glows white, drop cold water on it so thermal shock cracks
the iron.
**Lever (a condition, #1130):** the Keeper is quenched when water, or anything cold, reaches it while it glows white.
It never asks how the cold got there: a sluice, a bucket filled at the quench basins, a Create pipe or spout, an Ars
water glyph, an Iron's frost spell, ice or snow under its feet, powder snow, a snowball. What counts is data: the
`exile_frontier:quenching` fluid, block and damage type tags. **Built (#1130):** the heat meter, white heat, quench,
steam, brittle and blowout (`ThermalShock` in exile-rules, `ColdContact`, `FoundryKeeperEntity`); the sluices, the
renderer's heat tint and the rest of this plan are still to build.

## Not the Regent

Ian, 2026-12-03: "The Foundry Keeper needs to be a bit more distinct from the Slag Regent." Both were hunched,
blackened-iron furnaces with a glowing door in the chest, a chimney on top and cobalt bands, that slammed the floor
ahead, burst in a circle you ran out of, and flooded the floor with a molten channel at half health. They now split
along one line: **the Regent is the fire, the Keeper is the hand.** The Regent is a furnace that walks; the Keeper is
the caster that worked the furnaces, made of the iron it pours, so its iron heats and cold water cracks it. The verb,
sluices, pours, ridges, grab, cast copies and the Great Casting stay; everything below that the two shared moves to
one side (DESIGN-CALLS bosses 12).

| | The Foundry Keeper (rung 4) | The Slag Regent (rung 5) |
| --- | --- | --- |
| What it is | the caster, the hand that worked the furnaces | the furnace, a forge that walks |
| Body | tall, upright and lean (4.1 x 2.2 blocks), long legs, long tong arms | wide, squat and hunched (4.4 x 3.5), a knuckle-dragging maul |
| Colours | grey sand-cast iron, copper fittings, a pale fireclay crucible | rust-brown slag plates on blackened iron, cobalt flue rims |
| Top | a smooth cast mask with two round eyes, a parting line and a snapped sprue | a smelter's hood with a visor slit under a crown of five flues |
| Where its heat shows | its whole iron skin, grey when cold and white at white heat | seams, door and flue mouths: a fire inside a shell |
| Verb | quench: cold on white-hot iron cracks it | choke: shut the dampers and the fire starves |
| Melee | Tong Clap: the jaws sweep in from both sides; hug it or back off | Maul Slam: a strip straight ahead; step sideways |
| Its burst | Blowout, when left white-hot: jets along six lines; stand between them | Backdraft, after a gutter: a blast 8 blocks round; get clear |
| Floor | lines: pours that cool into cast ridges | pools and circles: globs, mortars, a tap run |
| Half health | the Great Casting: it casts your weapon; the floor stays | the Tapping: slag floods a channel down the court |
| Dissonant trail | none | Slag Trail |
| Its fire | a tool: the Mould Torch, one aimed jet from its right forearm that turns slower than you walk; circle it | its whole body: stacks, flues and the Backdraft's blast |
| In the air | Whirligigs: cast rotors that whirl after each player and burst like helicopter fireworks; keep moving | molten globs lobbed from the ladle |

## Who it is

The old crew built the Keeper to work the great floor when the furnaces were too hot for people: it carried the
crucible, poured, cast and kept the ledgers square. It was cast itself, in one pour from its own pattern, and it
still wears the marks: the parting line where the mould's halves met, the snapped sprue on its crown. It copies
what it is shown, as a caster does. When the order sank the Foundry it kept working, because nobody told it to stop (canon: [../lore/foundry.md](../lore/foundry.md)). It holds
the Archivist to his books and the stair to its seal. Cast iron does one thing badly: go from white heat to cold
water all at once. The crew knew that, and they hung the sluices.

## Summon and arena

- **Call.** Talk to the bound Archivist in the Archive after dark. The player speaking must have reached the
  Keeper's act on the Reckoning Board (Act 4). Earlier visitors hear when to return. Before it wakes: "It runs hot.
  The crew kept it in hand with the sluices. Pull a chain when it glows white, not before." The Keeper wakes
  **seated at its casting bench** (north wall, z = -12) and stays dormant until a player steps onto the hall floor.
  Then it plays a 60-tick wake (event 70) and the boss bar appears. Nobody is fought from 28 blocks up the stair.
- **Arena.** The Keeper's Hall as `FoundryBuilder.hall(keeperFloor, 13, 12, forge)` builds it: 27 x 27 blocks inside,
  12 high, Foundry stone walls, the stair shaft free-standing in the middle (5 x 5 stair ring and a railing at
  radius 3), a lava channel under copper grates in a square ring at |x| or |z| = 11, quench basins at z = -9 and
  casting basins at z = 9.
- **New dressing: four quench sluices.** A 3 x 3 sluice plate of copper grate is set into the floor at (±6, ±6), and
  a copper tank sits on the ceiling above each plate. Each plate has a pull chain at its outer corner
  (±8, ±8), 3 blocks up, out of the Keeper's path. Pulling it **primes** the sluice for 200 ticks: the tank creaks and
  water drips onto the plate. A primed sluice dumps 10 ticks after the Keeper's hitbox centre enters its plate, as a
  30-tick curtain of water over the 3 x 3. Then it refills for 400 ticks: the tank's blockstate goes empty, filling,
  full. Players under a curtain are put out and take no harm. Lanterns over the plates are skipped.
- **Arena rule (replaces the 30-block leash).** The arena is the hall's interior box. A player above the ceiling,
  up the stair, is out of the fight. With no player in the box for 200 ticks, the Keeper walks back to its bench and
  banks its fire: it heals 1% a second, **only up to the top of its current phase**, so a phase once taken stays
  taken. With nobody back for 1200 ticks it sits down dormant again, and the next visit re-wakes it.
- **Anti-cheese.**
  - Pillars and perches: anyone 3 or more blocks above the hall floor for 60 ticks becomes the target of its next
    aimed throw. In P1 that is a hot ingot, with the same tell as a cast copy. No perch in the hall is safe.
  - Blocks placed mid-fight glow, then melt to air after 100 ticks. The first time this happens, the group is told
    "Nothing but Foundry stone holds in this heat."
  - Water and cold are the lever, not cheese (#1130): any cold that reaches the Keeper counts, and it boils off
    whatever touched it, so each douse costs the group a bucket, a spell or a block of ice. A pipe left running steams
    it every second and keeps it from ever glowing white, which also denies the group the brittle window: a trade,
    not a skip. Cheese is leaving the fight (perching out of reach, digging out), and the rules above answer that.
  - Digging: the walls and floor are Foundry stone (about an hour a block before cobalt), so nothing changes there.
- **Hollow** seals the stair at the ceiling and floor with Keeper's Seal blocks until the fight ends (#183).
- **Fight end.** On death or reset, every temporary block (molten tiles, cast ridges) is put back.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** The hall is Foundry stone, placed blocks
already melt by the hall's rule, and the sluice plates, tanks and pull chains are levers, never touched. **At rest**,
seated at its casting bench, it pours: every so often its ladle tips into a casting basin and the cast hisses as it
goes into the quench basins. **In the fight** its heat shows in the floor: the copper grates over the lava channel
glow brighter as its heat climbs and flare white when it does, so its heat reads from anywhere in the hall, not only
off its body.

## Model

**As built (#1967, reworked for #2045, 2026-12-03).** A GeckoLib model from
`tools/textures/boss_drafts/foundry_keeper_rig.py`, painted and written by `bosses.py --only foundry_keeper`
(docs/bosses/README.md § Building a boss's look), drawn by `BossGeoRenderer` with `FoundryKeeperGeoModel`, to the
part tree below at scale 1.0; the hitbox is 2.0 x 4.0. The iron bones (`hips`, `shell`, the legs and arms and all
under them) carry the `heat` finish on their own **heat sheet** (`foundry_keeper_heat.png`, drawn over the intact skin
by `client/HeatSheet`), faded in with HEAT: none below 30, full at white heat. The crucible's molten surface, the
eyes and the torch's pilot glow on the glowmask from 45% cold to full; the mask never heats; `crucible_seam` shows only
in the Dissonant third phase; everything cools out over the 3 s death clip.
- **Why the body was missing (#2082, fixed 2026-12-03).** GeckoLib's glowmask cuts every texel it covers out of the
  base skin (`AutoGlowingTexture`: the glow pass draws it instead, with the base's colour and the mask's alpha). The
  `heat` finish used to paint every iron texel onto the glowmask, so 69% of the Keeper's skin (Regent 7%) lived only
  in the glow pass, which `FoundryKeeperGeoModel` fades to nothing when cold; the shader pack discards alpha under 0.1,
  so the iron vanished, and hot it showed only as flat full-bright glow. Now `skin.py` paints `heat` onto a separate
  sheet (`Skin.heat_image`), `bosses.py` writes it as `<model>_heat.png` when it has any, and `HeatSheet.Layer` (on
  every `BossGeoRenderer`) draws it emissive and translucent over the skin, per bone by the model's `GlowStrength`.
  The glowmask keeps only what really glows. A model that is no `GlowStrength` draws no sheet (it would stand
  white-hot all fight), and the sheet cache clears on a resource reload (#2166).
- **Redrawn from a ChatGPT sheet (2026-12-09, Ian: "needs a lot of love and visual distinction from the slag
  regent").** The 88-box hand build read as a grey brick golem, the Regent's read. ChatGPT drew a concept sheet
  (`boss_drafts/foundry_keeper_raw.png`, prompt beside it) and modelled the body to it in three rounds
  (`foundry_keeper_chatgpt_build.py`, briefed by `foundry_keeper_model_prompt.txt` and the two `_refine` prompts):
  320 boxes, a gaunt rod-limbed caster with light between its arms and body, a round flared fireclay crucible under
  its chin in riveted copper hoops, a helmet face with two big round eyes and the parting ridge, tongs to its shins,
  a pale two-layer canvas apron, the ladle slung across its back, a chained ledger at its hip. Every bone, parent and
  pivot is the old rig's, so the clips, hitboxes, cracks and Java stand. `foundry_keeper_rig.py` reads the draft
  (`drafted`), snaps its quarter-pixel trims to the 2x skin's half pixel, and paints its body iron in `steel`
  (cool blue-grey) instead of `cast_iron`, apart from the Regent's warm blackened and rusted iron. Its clips were
  keyed for the old body: `anim.py --ground` shows the walk lifting 1.4 px and the summon and vault dipping 1.8 and
  3.6 px, left to the animation audit (`tools/textures/anim_audit.py`, audit-2026-12-09.md).
- **Walk solved, hobbles unwrapped (2026-12-09, the animation audit).** The keyed walk beat twice the ladder's median
  for its height and skated its planted feet. `stride()` in `foundry_keeper_rig.py` now solves it: a 1.5 s cycle,
  two-bone IK putting each planted ankle on the floor as it travels 28 px back, the swing foot lifted at once into a
  5 px arc, the hips riding as high as the planted leg reaches (lowest at heel strike), grounded on the legs. The apron
  and the hip ledger swing out of the forward thigh's way; each arm swings back as its own foot comes forward. The
  hobbles were re-solved with `kneel.py`'s Euler unwrap (their 160-188 degree whips are gone). `anim_audit.py` scores
  `walk`, `hobble_left` and `hobble_right` 0. Re-baked with `tools/textures/bake_clips.py`, which re-bakes only the
  clips whose choreography changed instead of the whole boss.
- **Look (2026-12-03, Ian: "the foundry keeper also looks like shit").** Superseded by the redraw above. Kept the bones Java names; added a
  `visor` (a sooted cast plate with a brow and cheek flanges where the flat face plate was; the eyes burn through it),
  a gate and sprue stub and a parting fin on the crown, copper `*_pauldron` rims and ridges on the shoulder caps, an
  upper chest and three cast ribs a side on the shell, a belt buckle, shin greave ridges, darker seamed iron at the
  hips, and a hot `ladle` hung on the back of its shell. Previews: `geo_preview.py` before and after.
- **Clips and cues** (`FoundryKeeperEntity.CLIPS`, entity events 70-80): `tong_clap` (a string's clap; the
  jaws shut at 0.8 s on the 160° arc 2 to 3.5 blocks out, drawn by a `GroundArc` through `FrontierBoss.windup`),
  `pour` (lands at 1.2 s = `POUR_TELEGRAPH` 24), `cast_throw` (phase 2, every 60 ticks, the copy leaves the left
  tongs at 1.0 s with no spread), `quenched` (the 30-tick stagger), `blowout` (cued at the tell, six jets at 2.0 s =
  `BLOWOUT_TELL` 40), `stamp`, `summon` (16 beats of B06), `flame_arm` (the Mould Torch: lights at 1.0 s, burns to
  3.5 s), `whirligig` (the rotors leave the crucible at 0.8 s), `slop` (79: rocks back, the iron leaves the rim at
  0.8 s), `vault` (80: crouch on planted tongs, off the floor at 0.6 s, overhead at 1.35 s, the tongs land at 1.5 s,
  bent over them to 2.2 s), `death` (the quench, held 3 s), and the `idle` and `walk` loops on the world clock.
  Effects: `boss_drafts/foundry_keeper.effects.json`.
- **Strings of blows** (`KeeperCombos`, on `BossCombo`; Ian, 2026-12-03: fights that don't feel flat, the Slag Regent
  the model). The melee swing, or any free moment with a target, opens a string by where they stand: hugging it (under
  2.1 blocks) the **Crucible Slop**, in the jaws' band the **Tong Clap**, 7 to 16 blocks off the **Tong Vault** (when
  due). Each blow lands, it reads the dodge and answers: stepped in → slop (3 ticks on), backed out → it strides in
  and claps again, ran → vault; after the slop → clap; after the vault (once it straightens) → slop or clap. Links per
  string: 2, 3 in phase two, 4 in the Dissonant third; never the same victim twice; a string with no blood leaves it
  **spent** 24 ticks, steaming and still (`spent`), the window to punish. The torch, the rotors, the casts, the pours
  and the boiling channel wait out a string.
- **Crucible Slop** (`KeeperSlop`, 7 + 2 s burn): a 2.3-block ring round its feet, marked for 16 ticks; needs a hot
  crucible. The answer to whoever hugs it (the clap spares them).
- **Tong Vault** (`KeeperVault`, 10, every 160 ticks at most): it turns on whoever keeps 7 to 16 blocks off, plants
  its tongs, vaults on a scripted arc (`Leap`, 3 blocks high) and drives the tongs into where they stood at the cue;
  the 3-block ring is marked from the cue and fills as they land (30 ticks), so walking out of it is never hit. Only
  when the arc and landing are clear and inside its hall. Quenched in the crouch it stays down; quenched in the air it
  lands harmlessly. In a Hollow world its old untold leap is gone: keeping off makes the vault due at once.
- **The hall joins in** (`KeeperChannel`, phase two on): every 240 ticks, the player farthest from it who stands by
  molten metal (the channel under the grates, the casting pits: any non-water fluid within 4 blocks) sees each molten
  spot near them marked for 30 ticks while it stamps; then iron spits up through the grates, 8 + 3 s burn to whoever
  stands over one. It reads the floor, so a hall without molten metal never boils.
- **Weight** (`BossImpact`): shakes on the clap, slop, vault (0.6), pour, blowout (0.7), quench and phase turns;
  hit-stop on the clap (3) and the vault (4, or 3 on the floor).
- **Phase turns** (`phaseBeat`): it stamps and reels 30 ticks, its crucible boils over (iron up out of the pot, steam
  off the floor) and takes a pour's heat toward white, opening the quench; the Dissonant turn cracks the crucible in a
  ring of sparks.
- **Its end** (`KeeperDeath`, `deathBeat`/`deathEnd`, 60 ticks): it dies by its own verb, a quench. Its iron flares
  white one last time as steam bursts off it, then cools out over 2 s; it shudders rigid, sinks to its knees, its
  crucible tips forward and pours the last of its iron at 1.7 s; the cast cracks with a ping at 2.4 s; at 3 s its shell
  splits in sparks, soot and steam over the setting pool, with the biggest shake.
- **Mould Torch and Whirligigs** (`KeeperRanged`, on the shared `FlameJet` and `Whirligigs`): numbers as in Attacks.
  The rotors are server particles; the nozzle (`right_nozzle`) sits inside the right forearm until the clip slides it
  out.
- **Its own particles** (#2061; README § Building a boss's look, step 4): the caster's matter, never vanilla's
  stand-ins and never the Regent's slag. `boss_particles/foundry_keeper.json`, sprites hand-pixeled in
  `boss_drafts/foundry_keeper.particles.txt`: `spatter` (clean molten iron beads that pop off the crucible and cool from
  white to dull red; they took lava's and falling lava's places), `flare` (the crucible's pale-gold flame), `torch` (the
  Mould Torch's jet: a blue-white core that billows yellow and tears orange), `spark` (forked iron sparks: the clap,
  the tongs breaking), `glint` (white heat off its skin), `soot` (black foundry smoke), `steam` (the quench), `star` and
  `burst` (the Whirligigs' gold stars and their burst), and `mark`, the floor's heat under every ground tell, flat, lit
  and seen far off and at the fewest particles. `FlameJet` and `Whirligigs` take their particles as a `Look`, so another
  boss draws them in its own. Only the freed Archivist's poof stays vanilla: that is his going, not the Keeper's matter.
- **Parts** (`boss/parts`, #890): the mask (`head` zone, weak 1.25); the crucible behind its copper cradle (0.7 until
  the `cradle` zone breaks at 6%, chipping copper, then 1.5 into the bare pot); the left tongs (5%, ending the cast
  throws); each shin (6%, 0.9) breaks at the knee. One gone, it drops onto that knee (#2093, `Kneel`) and hobbles on
  its good foot with that side's tongs as a crutch (29 px a 26-tick step, 1.4 blocks/s, turning 7° a tick), no vault,
  and in reach its opener is the kneel strike, tongs and torch arm hammered into the floor before it (20 ticks, a
  2-block ring 2.2 out). Both gone, it falls on its face (`Gait`): its strip marked, it goes over at 24 ticks (0.6× its
  attack on anyone under it), lies downed, pushes up onto its arms and crawls on its tongs, 0.9 blocks/s. Fallen it
  pours, burns, throws, strings and vaults nothing; its one blow is the left tongs raised off the floor and brought down
  ahead (`prone_strike`, 20 ticks, a 2-block ring, within 35° of its facing). Its heat, blowouts and (phase two) the
  boiling channel go on. Cracks: `foundry_keeper_cracks.png`.
- Not yet built from the plan below: the grab, the Great Casting and its cast parts, the crucible-crack scene, the
  sluices and ridges, and a heat hue (the glow brightens with heat but does not change colour).

**Silhouette:** a tall, upright, lean cast-iron figure on long legs, carrying an open fireclay crucible in a copper
cradle at its chest, a smooth cast mask for a head, and long tong arms that hang to its shins. Nothing on it is a
furnace: no chimney, no door, no grate, no plates. It wears its casting: a parting line runs over its crown and
down its sides and back, and a snapped sprue stub sits on top of its head. **Size:** 4.15 blocks to the sprue (66.5
px), 2.1 blocks across the shoulder caps (34 px), 1.1 blocks deep with the crucible. Scale 1.0. **Hitbox** 2.0 x 4.0
(the Regent's is 3.5 x 4.4: the Keeper is the narrow one).

Part tree. Model pixels, y up from the soles, the front at -z, its left at +x (the rig's frame); each box is its
centre and size w x h x d. Bones without boxes are pivots, so the heat glow (below) can sit on the iron and not on the
crucible or the eyes.

| Part | Parent | Pivot | Boxes |
| --- | --- | --- | --- |
| left_leg / right_leg | root | (±5, 30, 0) | thigh 7x11x7 at (±5, 24.5, 0); its `*_shin` (pivot at the knee, y 18.5) 6x11x6 at (±5, 12.5, 0.5), which breaks at the knee and brings it to its knees (#2093) |
| *_knee | *_leg | (±5, 18.5, 0) | copper collar 7.5x2.5x7.5 |
| *_boot | *_leg | (±5, 7, 0) | boot 8x7x11 at (±5, 3.5, -1); sole 8.5x1x12 at (±5, 0.5, -1.5) |
| body | root | (0, 30, 0) | none: the hip pivot |
| hips | body | (0, 30, 0) | pelvis 14x5x9 at (0, 32.5, 0.5) |
| belt | body | (0, 35, 0) | copper girdle 15x1.5x10 at (0, 35.5, 0.5) |
| torso | body | (0, 35, 0.5) | none: upright, no hunch |
| shell | torso | (0, 35, 0.5) | waist 12x6x8 at (0, 38.5, 1); chest 20x12x10 at (0, 47, 1.5); shoulder yoke 26x3x9 at (0, 53.5, 1.5) |
| maker_plate | shell | (0, 47, 6.75) | cobalt maker's plate 4x3x0.5 on its back, the order's one mark on it |
| crucible | torso | (0, 42, -2) | fireclay pot 12x11x8 at (0, 46.5, -6); foot 9x2x6 at (0, 41, -6); rim 13x1.5x9 at (0, 52.25, -6); lip 3x1.5x3 at (0, 52.25, -11) |
| crucible_molten / spout_glow / crucible_seam | crucible | | molten surface 11x0.5x7 inside the rim; the lip's pour; the Dissonant crack, 1.5x8x0.5 down the pot's front (all glow) |
| cradle | crucible | (0, 47, -6) | copper hoops 13.5x1.5x9.5 at y 44 and 49.5, two front straps 1.5x7x0.8, two hangers 1x3x1 up to the yoke. The breakable zone: beaten off, the pot is bare |
| head | torso | (0, 55, 1.5) | none: the neck pivot |
| mask | head | (0, 55, 1.5) | skull 11x10x10 at (0, 60, 1.5); chin 9x2x6 at (0, 56, -1); sprue gate 4x1x4, sprue stub 2.5x2.5x2.5 and parting fin 11.4x0.6x0.8 on the crown |
| visor | mask | (0, 60, -4) | sooted cast plate 12x10.5x1 at (0, 59.75, -4); brow 12.5x1.5x1.5; cheek flanges 0.5x7x4 either side |
| eyes | head | (0, 61, -4.6) | two round eye holes 2x2x0.5 at (±2.5, 61, -4.6), burning through the visor (glow) |
| ladle | shell | (0, 47, 6.5) | a hot ladle hung on its back: bowl 6x5x5, rim, a rod up over the shoulder, a hook |
| *_pauldron | *_arm | (±11, 52, 1.5) | copper rim 9x1.5x9 and ridge on each shoulder cap |
| left_arm / right_arm | torso | (±11, 52, 1.5) | shoulder cap 8x5x8 at (±13, 52, 1.5); upper arm 5x13x5 at (±12.5, 45, 1.5) |
| *_elbow | *_arm | (±12.5, 38.5, 1.5) | copper collar 6x2x6 |
| *_forearm | *_arm | (±12.5, 38.5, 1.5) | forearm 5x13x5 at (±12.5, 31.5, 1.5) |
| *_cuff | *_forearm | (±12.5, 25.5, 1.5) | copper cuff 6x2.5x6 |
| *_tongs | *_forearm | (±12.5, 24.5, 1.5) | palm 6x3x6 at (±12.5, 23, 1.5); hinge 7x1x2 at (±12.5, 21, 1.5) |
| *_jaw_in / *_jaw_out | *_tongs | (±12.5 ∓ 2, 21, 1.5) | jaw 2.5x11x2.5; hooked tip 2x1.5x2.5; zRot ±25° opens them |
| great_cast_blade / great_cast_head | right_tongs | | as before: the cast copy in boxes, hidden unless CAST_KIND says |
| right_nozzle | right_forearm | (-12.5, 31, 1.5) | the mould torch: a cast tube 3x8x3 with a 4x1.5x4 flared mouth, sheathed inside the forearm at rest; the flame_arm clip slides it 10 px out through the tongs' hub |
| right_pilot | right_nozzle | | the pilot flame, 2x0.3x2 in the mouth (glows) |

The arms hang 42 px from the shoulder (y 52) to the jaw tips (y 10), at its shins, so they sweep a band 2 to 3.5
blocks round it when they swing out: the Tong Clap's reach. The small cast copy in the **left** tongs is the real
item, drawn at vanilla item scale by an item-in-hand layer; the great cast is drawn in boxes so it keeps 1/16 texels.

- **Palette:** sand-cast grey iron (the `iron` ramp, #46464C to #A9A9B0, a fine sand grain, soot on its tops), copper
  fittings (`copper`, #8E4A22 to #E39A5A: knees, belt, elbows, cuffs, the cradle), a pale fireclay crucible
  (`raw_clay`, #8A7B5C to #DDD0A8), molten iron (`ember`), one small cobalt plate. No blackened iron, no rust-brown,
  no cobalt bands: those are the Regent's.
- **Finishes:** smooth cast faces with a parting line (`seams`) on the mask, shell and limbs, never rows of rivets
  (the Regent is riveted and plated). Worn bright edges on the iron and copper.
- **Heat on its skin.** The iron's heat sheet is painted all over (`heat` finish: molten shades, brightest at the
  edges, where thin iron heats first; its own `_heat.png`, never the glowmask, which would cut the iron out of the
  skin, #2082), and `FoundryKeeperGeoModel` fades it in with HEAT on the iron bones (hips,
  shell, legs, arms and all below them): nothing below 30 heat, the edges warming red-orange past it, the whole body
  bright at white heat. The crucible's molten surface and the eyes glow from 45% cold to full at white heat. The mask
  never heats, so at white heat it is a dark face with two burning eyes on a glowing body. The five belt lamps go:
  the body is the meter. Everything cools out over the death clip.
- **Multipart:** the mask is the weak spot (1.25, the `head` zone); the crucible behind its copper cradle (0.7, the
  `cradle` zone, beaten off at 6%, then 1.5 into the bare pot); the left tongs (5%, ending the cast throws). Plus one
  `PartEntity`, the left tongs, during a Tong Grab, so allies hit the arm that holds their friend.

```
           ▄            sprue stub
        ▐█████▌         cast mask: two round eyes, a parting line over the crown
        ▐█◉ ◉█▌
     ▄▄▄▄█████▄▄▄▄      shoulder yoke and caps
    ▐██▌▐██████▌▐██▌
     ██ ╔▓▓▓▓▓▓╗ ██     the fireclay crucible in its copper cradle, molten at the rim
     ██ ║▓▓▓▓▓▓║ ██
     ▀▀ ╚══════╝ ▀▀     copper elbows
     ██  ▐████▌  ██
     ╪╪  ▐████▌  ╪╪     copper cuffs, tongs below
     ╿╿  ██  ██  ╿╿     tongs at its shins
         ██  ██         long legs, copper knees
        ▐██▌▐██▌
```

## Animations

Server-driven entity events, or synced data: `PHASE` (int), `HEAT` (0-100), `STATE` (dormant, active, casting,
white_hot, brittle, banked), `CAST_KIND` (none, blade, head), `CAST_ITEM` (ItemStack), `GRABBED` (entity id).

| Name | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| idle | client, always | 40 loop | the crucible slops in its cradle, torso sways ±1°, heat shimmer off its shoulders |
| walk | limb swing | 20 loop | legs ±25°, arms ±18°, torso bob 0.5 px |
| wake | event 70 | 60 | rises from its seated slump, eyes light, the crucible's surface brightens |
| tong_clap | event 4 | 30 | both arms swing out wide, jaws open (0-16), sweep in and clap shut ahead (16-19), hold (19-30) |
| pour | event 71 | 40 | torso leans 15°, crucible tips 40° so the spout points down the line (0-28), holds and rights (28-40) |
| cast_throw | event 72 | 28 | left tongs dip into the crucible and lift the glowing copy (0-12), wind back (12-20), throw (20-24) |
| grab_reach | event 73 | 20 | left arm reaches level, jaws open 30° (0-20), snap shut at 20 |
| grab_hold | GRABBED set | ≤60 | arm lifts to shoulder height, shakes every 20 ticks |
| grab_slam | event 74 | 16 | arm drives down to the floor |
| great_casting | event 75 | 160 | stamps (0-20), crucible boils over (20-40), right tongs plunge in (40-80), cast drawn up glowing (80-120), held aloft (120-160) |
| cast_sweep | event 76 | 34 | cast wound back across the body (0-20), sweeps 180° (20-26), follows through |
| cast_pound | event 77 | 36 | cast raised overhead (0-22), driven down (22-25) |
| quenched | event 78 | 30 | recoils, arms flung wide, head back, shudders; crack overlay on |
| blowout | event 79 | 60 | plants wide (0-10), arms flung back, its parting lines split white (10-40), the jets at 40 |
| crucible_crack | event 80 | 60 | left tongs clamp the rim, the seam opens (Dissonant) |
| recast | event 81 | 60 | right tongs back into the crucible, a new cast drawn |
| death | vanilla death, 60 ticks (built 2026-12-03) | 60 | the quench: rigid recoil (0-4), shudders (6-12), sinks to its knees (22), the crucible tips and pours (34), slumps over its tongs (48), held to 60 |
| slop | event 79 (built) | 26 | rocks back (0-9), jerks the crucible forward and the iron slops over (14-16), recovers (16-26) |
| vault | event 80 (built) | 44 | crouches on planted tongs (0-10), pushes off (12), tucks and rises (19), tongs overhead (27), slams down (30), bent over them (30-44) |
| flame_arm | event 77 (built) | 82 | right arm comes up level, the right jaws peel open sideways and the nozzle slides out between them, the pilot sputters (0-20); the jet, the left hand braced on the crucible (20-70); the nozzle withdraws and the jaws close (70-82) |
| whirligig | event 78 (built) | 32 | right tongs dip into the crucible (0-10), whip up overhead and fling the rotors (10-16), the crucible jolts and spits; recover (16-32) |

## Attacks

Damage is a share of an on-band player's effective health (level 34, on-band armour). Every attack deals mob-attack
damage, not fire damage, so Fire Resistance stops only the burn. **Pacing rule:** at most one floor tell (pour,
blowout, remelt) and one body tell (clap, strike, throw, grab) run at once. A blowout or remelt waits for a pour to
land. If it is quenched mid-tell, the tell fizzles out visibly and hits nobody.

**Heat (every phase).** Each pour adds 25 heat (a double pour 30), and it gains 1 heat a second (2 in P2). At 100 it
is **white-hot** for up to 300 ticks: the glow goes white, sparks fall, a kettle whistle loops, it takes ×0.5
damage, and it pours every 70 ticks instead of 110.
- **Quenched** (cold reaches it while heat ≥ 80: a sluice dumps, or any other road): a 30-tick stagger, then
  **brittle** for 200 ticks. Brittle means ×1.6 damage taken, no pours and no heat gain. Heat resets to 0.
- Cold below 80 heat only steams: heat -20, no brittle. Cold counts once a second at most.
- The glow is the tell, on its own iron: grey when cold, its edges red-orange as it works, flames off its shoulders
  from 80 heat (quench now), the whole body bright with white sparks and a kettle whistle at white heat, and six spark
  lines on the floor while it plants for a blowout.
- Not quenched in 300 ticks: **Blowout**, and heat resets to 40.

### Phase 1: working heat (100% to 50%)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Tong Clap | both arms swing out wide to its sides, jaws grind open; 16 ticks; facing locks at tick 0; the arc is marked on the floor and two spark bars run in from its ends, meeting in front as the jaws do | the jaws sweep in and clap shut across its front: a 160° arc from 2 to 3.5 blocks out; 1.5-block knockback | step in against its body (inside 2 blocks), get behind it, or back out past 3.5 | 28% |
| Pour Line | crucible tips, glug and hiss; a dense line of sparks every 2 ticks; 28 ticks | 14-block line from its feet toward the target, 1.8 wide. The line stays **molten** for 100 ticks (6% a second inside), then cools into a **cast ridge** (half-block, 600 ticks, at most 6; the oldest crumbles first) | one step sideways off the line. Later pours stop at the first ridge they meet, and cast copies shatter on ridges, so a ridge between you and it is cover | 22% + 3 s burn |
| Tong Grab | left arm reaches level, jaws open with a clack-clack ratchet; 20 ticks; once per 300 ticks, never on someone grabbed in the last 600 | catches whoever is in the 1.5 x 2 x 1.5 box at the jaws (2.2 blocks ahead), lifts them, crushes for up to 60 ticks, then slams them down | step out of its front at mid range. Allies free you by hitting the left tongs for 3% of its health (about two on-band hits each from two players); the held player's own hits count double, so a solo player gets out alone. After release or the slam: 60 ticks untargeted, and 20 ticks immune to its damage | 8% catch, 8%/s held, 16% slam (40% if nobody helps) |
| Blowout | only after 300 white-hot ticks: it plants, its parting lines split white, a whistle rises; six spark lines run 7 blocks out from its feet, 60° apart, set as it plants; 40 ticks | molten iron jets along the six lines, 1.8 wide | stand between two lines (the gaps widen outward); or quench it first, which cancels the blowout | 40% + 3 s burn |
| Mould Torch (Ian, 2026-12-03: "one arm should be able to turn into a flamethrower") | at most every 200 ticks, when the target stands 4.5 to 10 blocks off and the crucible is not cold: it turns to them, the right jaws peel open and a nozzle slides out of the forearm, the pilot sputters; a flame lane 9 blocks long marks the floor, its bar running out; 20 ticks | a jet of flame 2 wide from the nozzle, 9 blocks long or to the first block in its way, for 50 ticks. It turns after the target at 30° a second, slower than a walking player circles it at 6 blocks. Feeds from the crucible: +15 heat | circle round it, close inside the jet's start, or put a block (a ridge) between you; quenching it puts the torch out | 7% every half second + 3 s burn |

### Transition: the Great Casting (50%)

It stops where it stands and takes no damage for 160 ticks. It stamps, and the crucible boils up over its rim. The iron it
spits up hangs over each player in the hall (up to four) as an ominous item spawner showing a cast of what they hold
(a scorchsteel ingot for an empty hand), chimes, and 3-6 s later falls straight down as a hot cast where they stood:
read the drop, then step out from under it (`boss/OminousDrop`, `KeeperPour.spit`; #1482). The
hall's floor stays as it is. The right tongs plunge into the crucible and draw out a glowing cast-iron copy of the **tool held by the player who has dealt the
most damage**. The copy is a blade if that tool is in `#minecraft:swords` or `#minecraft:axes`, and a head
otherwise. Chat: "The Keeper casts Ana's Scorchsteel Cleaver." Heat is set to 60, and the group can prime sluices
during the scene.

### Phase 2: the great cast (50% to 0%, or to 25% in Dissonant)

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| Great Cast: sweep (blade) | cast wound back across its body, scraping screech, blade glows brighter; 20 ticks | 180° front arc, 4.5 blocks (arm plus blade), ground to 2 blocks up | back out past 4.5 blocks, or get behind it | 30% |
| Great Cast: pound (head) | cast raised overhead; 22 ticks | 3 x 3 centred 4 blocks ahead, where the head lands | sidestep 2 blocks | 30% |
| Double Pour | as Pour Line, both lines at once; 28 ticks | one line at the target and one at the farthest other player. Solo: a V 30° either side of the target | step off your line. Ridges still stop both | 22% each |
| Cast Copy | left tongs lift a glowing copy of the target's held item, hiss, wind back; 20 ticks | thrown at where the target stood at release, 1.3 blocks a tick, **no spread**; replaces the built 45-tick throw at 4.0 inaccuracy | strafe after it throws, or put a ridge in the way | 14% + 3 s burn |
| Tong Grab | as in P1, left hand only | as in P1 | as in P1 | as in P1 |
| Blowout | as in P1 | as in P1 | as in P1 | 40% |
| Mould Torch | as in P1 | as in P1 | as in P1 | as in P1 |
| Whirligigs (Ian, 2026-12-03: "a helicopter firework attack") | every 220 ticks: the right tongs dip into the crucible and whip overhead, the crucible spits; 16 ticks. Then three cast rotors (five in the Dissonant phase) leap out whirling, two glowing blades shedding sparks, with a firework whistle | each rotor takes a player in turn (the target first), climbs to 2.5 blocks and drifts after them at 2.4 blocks a second, a ring 2 blocks round marked on the floor under it. 80 ticks after the fling it stops and hovers; for its last 20 ticks the ring fills and the whistle climbs; then it bursts. +10 heat | keep moving while they chase, and walk out of a ring once it stops and fills; spread out so the bursts don't stack. Or quench one (Ian, 2026-12-07, #2054): a snowball, a thrown water bottle, a frost bolt, or water or ice within a block of a rotor puts it out with a hiss, and it never bursts (`ColdContact.near`) | 14% + 2 s burn |

**Quenching the great cast:** a quench in P2 also **shatters the cast** (crack, shards). It fights with bare tongs
(Tong Clap) for 300 ticks, then recasts over 60 ticks. It takes damage during the recast, so that is a free window.

## The memorable moment

**It casts your weapon.** At half health the Keeper stands still in its hall, plunges its tongs into the crucible
at its chest and draws out a three-block cast-iron copy of the tool the best player in the
group is holding. Chat names it, and the Keeper fights the rest of the phase with it. The shot that completes it:
the group lures the white-hot Keeper under a sluice, the curtain drops, and the hall fills with steam. A crack like
a rifle shot follows, and the great cast breaks apart in its hand.
**Build:** event 75 plus the `CAST_KIND` and `CAST_ITEM` synced data. The cast is drawn by model parts. A 0.5 s
camera shake runs on the quench crack.

## Difficulty and fairness

- **First attempt.** The group fights it like a big golem. The first white-hot catches them: hits glance off
  (×0.5), pours speed up, and about 40 s in a Blowout's jets catch whoever stands on its lines, on top of a clap. A group that hasn't
  read the Archivist's line or the dripping tanks takes a blowout every 28 s. Its kill time drifts past 4 minutes,
  and P2's double pours and great-cast sweeps catch the tired. Usually a wipe.
- **Mastery.** One player watches its iron and primes the sluice nearest the Keeper's path as its body turns
  orange. Another player kites it across the plate. That gives a quench every ~35 s, each with 10 s at ×1.6 damage,
  and no blowouts at all. They fight beside ridges and shatter the great cast early. Kill in ~150 s, against ~240 s
  for a group that never quenches.
- **Why each death is yours.** Every tell is 16 ticks or more, with its own sound. Clap and sweep facing locks at
  the start of the tell. The floor shows each pour before it lands. Cast copies fly without spread. Heat is on the
  Keeper's own iron for everyone to read. A blowout comes only after 15 s of white heat you could have ended. The
  largest single hit is 40%, so nothing one-shots from full. The boss never breaks one of Exile Core's limbs (its
  hits floor each limb at 1). Pours land on the legs, claps and grabs on the torso.
- **The hardest combination** is in P2: white-hot near blowout, a double pour telegraphed, a cast copy wound up and a
  sweep coming. **The way out:**
  - The pacing rule holds the blowout until the pours land.
  - Pour lines and the blowout's six lines all run outward from its feet, so the gaps between them run outward too.
    Back out along a gap, past the 4.5-block sweep.
  - Then strafe the throw.
  - In Dissonant, Adrenaline's dodge goes through any one of them.
- **Group size.** Health scales ×(1 + 0.75 × (players - 1)). For one player: the V pour, double-weight self-release,
  and the 200-tick prime window let a soloist prime a plate, then stand on it and step off as the Keeper arrives. For
  eight: heat gains +10% per player over four, so quenches stay on rhythm, and cast copies go to two targets at once.
  There are still four sluices.

## Adds

None. The pressure is the floor (molten lines, ridges) and its own cast copies. The Foundry's guardians
(#56) stay in the labyrinth.

## Resonance modes

- **Dissonant: the cracked crucible (25% to 0%).** A 60-tick scene (event 80): its left tongs clamp the crucible,
  and a white seam opens down the front. The grab is gone, because that hand holds the crucible together.
  - **Crossed Pour (built):** the line toward you, plus a second line across it through where you stand; 28 ticks;
    22% each.
  - **Remelt:** every ridge glows for 30 ticks, then floods one block either side for 60 ticks; 22%. Leave your
    cover when it glows.
  - **Paired Casts:** two copies, at the target and the nearest other player; 20 ticks.
  - **Great Cast strikes**, as in P2.
  - Heat climbs twice as fast and brittle lasts 140 ticks.
  - **Dissonant-only modifier:** *Brittle Cast* (Exile Tinkers). Your hit on a wet enemy (in water or rain, or doused
    in the last 3 seconds) leaves it brittle for 60 ticks; your next hit on it deals +4 and ends the mark. It is the
    quench in your hand. (It was Thermal Shock, the Regent's Smother verb: DESIGN-CALLS bosses 11.)
- **Hollow: it learns where the water falls.** After its first quench it walks around any primed plate. The group
  now has to pull the chain while it is already standing on the plate: the 10-tick drop is shorter than the ~20
  ticks it takes to cross 3 blocks. The arena seals (#183). The built Hollow behaviours (the stillness pool and the
  leap with no tell) go; see Open questions.

## Drops

The Archivist is freed on the first kill, so in-world refights wait on #114. The Recurrence runs it again.
- **Core:** the Cold Crucible, **one per participant** (each player in the hall at death). Set at a bench with the
  Mossback Engine's Gearwork Heart (each fighter has their own from Act 3) it is the Keeper's Crucible (Ian's Q7,
  2026-12-16, #3567; a step after the fight, and the Heart's use). The Descent still opens on the kill. The Crucible crafts the fourth
  harness slot, which is per player, and opens Tinkers alloying and the Descent.
  The harness is built (#3459, not compiled): `exile_frontier:crucible_harness`, 3 scorchsteel ingots and 3 leather
  round the Crucible (handed back by the grid); used once, it opens one accessory slot for that character for good.
- **Material:** Scorchsteel, 8-14 ingots per participant. A Tinkers head material whose role is fire-touched heads
  (`tconstruct:scorching`, as shipped).
- **Trophy part:** *Keeper's tong jaws*, a Scorchsteel pickaxe or hammer head with the Keeper's look. One per world,
  to the top-damage player.
- **Gems:** one rare Apotheosis gem per participant. Rare starts at level 20 and the band is 28-36.
- **Beads:** 40-60 topaz beads per participant, named in the table as a fixed count, never a worth (Ian, 2026-12-13). This replaces the loot table's 3-6 gold ingots. Built, not compiled (#3487): each player's roll of `vaults/foundry_keeper.json` pays 40-60 topaz beads where it paid the gold, first kill and repeat alike.
- **Repeat** (Recurrence or a #114 refight): Scorchsteel and beads only, with the Crucible once per player who lacks
  one.
- **Vault** (#1482): the per-player share stands in a vanilla vault set where its shell split (`boss/BossVault`).
  The Keeper drops one Cast Key per fighter; each player turns one in for one roll of
  `loot_table/vaults/foundry_keeper` (8-14 scorchsteel and 40-60 topaz beads). Each
  fall sets a fresh vault, so a refight's vault opens again for everyone.

## Sound

Under `exile_frontier:entity.foundry_keeper.*`:

| Event | What it sounds like |
| --- | --- |
| `wake` | iron grinding as it stands, the crucible slopping in its cradle |
| `step` | cast iron on stone, with a slosh of metal inside |
| `clap_windup`, `clap` | jaws grinding open as the arms swing wide; then a ringing clang as the jaws meet |
| `pour_tip`, `pour_land` | a heavy glug and rising hiss; then a splash and sizzle |
| `metal_cool` | the tick-tick of iron setting as a ridge forms |
| `tongs_open`, `grab`, `grab_slam` | a ratchet clack-clack; the jaws shutting; a body thrown down |
| `cast_draw`, `cast_throw` | a wet hiss from the crucible; a heavy whoosh |
| `heat_tick` (loop) | iron ticking and pinging as it heats, quicker with heat (a furnace's roar is the Regent's) |
| `white_hot` (loop) | a high kettle whistle |
| `sluice_prime`, `sluice_dump` | a tank creak and dripping; a rush of water |
| `quench` | a huge hiss, then the sharp ping of cast iron cracking |
| `blowout_whistle`, `blowout` | a 40-tick rising whistle; six hissing jets of molten iron |
| `torch_open`, `torch` (loop) | a piston grind as the jaws peel open and the nozzle slides out, a pop as the pilot lights; a steady roar while it burns |
| `whirligig_fling`, `whirligig_whirl`, `whirligig_burst` | a slosh and a whip-crack; a firework's launch whistle, rising as the fuse runs out; a firework's bang and twinkle |
| `great_cast` | a deep bell note of a mold struck, under a floor rumble |
| `cast_shatter` | a cast breaking into shards |
| `crucible_crack` (Dissonant) | a long splitting groan |
| `death` | a settling creak as it cools, and one last ping |
| `vault_land` | the vault's landing: iron and slag thrown on the floor (stand-in anvil landing, #2163; `KeeperVault`) |

`quench` plays at the first tick of its death too (`KeeperDeath`; stand-in fire going out, #2163).

## Build plan

**Changes to the code as it is.**
1. **Melee.** The built melee is a wound-up slam on a ring 2.5 ahead, the Regent's Maul Slam again. It becomes the
   Tong Clap: the same 16-tick wind-up, facing locked, landing on a 160° arc 2 to 3.5 blocks out, marked on the floor
   by an arc tell (a `GroundArc` beside `GroundMark` and `GroundLane`). Drop `MeleeAttackGoal` as the trigger.
2. **Pours.** `POUR_TELEGRAPH` goes from 24 to 28 ticks, with denser spark marks. Lines stop at ridges. Molten tiles
   and cast ridges are temporary blocks. Add the P2 double pour and V pour. Keep the Dissonant cross.
3. **Cast throw.** Inaccuracy 4.0 becomes 0. Period 45 becomes 60, with a 20-tick tell. `CAST_ITEM` syncs the copy
   shown in the left tongs. P1's perch answer reuses it with an ingot.
4. **State machine.** Add `HEAT`, `STATE` and `CAST_KIND` beside `PHASE`, plus the Great Casting scene (invulnerable,
   160 ticks), white-hot, quenched, brittle and blowout. P2 starts at 50% only through the scene.
5. **Blowout.** The 6-block disc becomes six lines 7 blocks long, 60° apart, set when it plants, drawn in spark
   lines through the tell; a player within 0.9 of a line is hit.
6. **Arena.** The 30-block leash becomes the hall box. Banking heals only to the phase top. The Keeper spawns
   dormant at the bench (`Layout.keeper` moves to (0, f+1, -11)) and wakes on entry. Recurrence passes its own box.
7. **Hollow.** Remove `learn()`: the leap has no tell, and two counters break the one-counter rule. Add the
   sluice-avoid counter.
8. **Size and look.** Hitbox goes to 2.0 x 4.0 (the built 2.4 x 3.6 was the furnace's). The rig is redone to the
   part tree above at scale 1.0, drawn by `BossGeoRenderer`, with the heat glow on its iron (Model, Heat on its skin).
9. **Numbers.** Damage moves from fixed numbers (12, 9/12, 7) to shares through a boss damage helper. Health stays
   900 base until Core's level scaling lands, then is tuned to the 150 s target.
10. **Bestiary.** Level 40 becomes 34, in band. The behaviour text gains heat, quench and the clap.
11. **Loot.** Gold ingots become topaz beads. The Crucible goes to every participant. Add the gem and the trophy
    part.
12. **Death.** Also put temporary blocks back and reset the sluices.
13. **Mould Torch and Whirligigs (built, #2045).** The flame arm and the helicopter fireworks, on general pieces any
    boss can use: `FlameJet` (an aimed jet that turns after a target at a set rate and stops at the first block) and
    `Whirligigs` (server-drawn rotors that chase players, ring the floor under them and burst on a fuse).

**New classes.** Java has no 600-line limit, but the 320-line entity would grow past 800, so split it:
- `boss/keeper/` holds `FoundryKeeperEntity` (sync, lifecycle, phases), `KeeperAttacks` (clap, strike, grab, throw),
  `KeeperHeat` (meter, quench, blowout) and `KeeperArenaFeatures` (sluices).
- `foundry/QuenchSluiceBlock` plus its block entity (tank: primed, empty, filling, full), with the pull chain as its
  child block.
- `KeeperTongsPart` (`PartEntity`).
- `FoundryBuilder.dressForge` adds the four sluices.

**Shared boss primitives** (a `boss/core/` package, so the Slag Regent, Gale Orrery and Tolling Ring can move onto
it):
- **Telegraph:** a tell length, an event id, a sound, then the strike, with a tell-length floor of 16 ticks checked
  by test.
- **Phase machine:** synced phase, scripted transitions with an invulnerable window.
- **Arena bounds:** a box leash, banking to the phase top, the in-arena player list, the Hollow seal hook.
- **Ground line shapes:** line, cross, V and spokes (the blowout), with obstruction stop; #56's Cinder Acolyte reuses
  it. An arc tell for sweeps (the clap, the great cast's sweep).
- **Temporary blocks:** timed hazard tiles and terrain that revert and clean up on fight end and on chunk unload.
  The Slag Regent's glob fire can move onto it.
- **Arena build rule:** melt, forbid or allow placed blocks, and forbid water.
- **Pacing:** one floor tell and one body tell at a time.
- **Grace window** after any hold or knockdown.
- **Boss damage as shares.**
- **Synced boss meter** for client tints.
- **Per-participant loot.**
- **Arena kit:** stamps temporary sluices as a free-standing copper gantry in the Recurrence's Wake Hall arena.

**GameTests.**
- `keeper_tells_meet_floor` (every attack ≥ 16 ticks from event to damage).
- `keeper_clap_spares_the_hug` (a player 1.5 from it and one behind it take nothing; one 3 ahead is hit).
- `keeper_blowout_between_lines` (a player between two lines at 4 blocks takes nothing; one on a line is hit).
- `keeper_torch_turns_slower_than_a_walk` (the jet covers a player on its line, spares one beside it, behind it or
  past its end, and turns at most its rate a tick) and `keeper_whirligig_burst_ring` (the burst hits within 2 blocks
  of the point under the rotor and spares 2.5): `KeeperShapesGameTest`, written, not yet run.
- `keeper_pour_stops_at_ridge`.
- `keeper_quench_needs_white_heat` (80 gives brittle, 50 only steams). Written for #1130 (not yet run):
  `BossLeverGameTest.keeperQuenchedByPouredWater` (a bucket's water, no sluice) and
  `keeperSteamedByIceBelowTheGlow` (ice under it at 50 heat).
- `keeper_blowout_after_300`.
- `keeper_grab_released_by_arm_hits` (and the grace).
- `keeper_casting_invulnerable`.
- `keeper_banks_only_to_phase_top`.
- `hall_placed_blocks_melt`.
- `cast_copy_has_no_spread`.
- `keeper_dissonant_third_phase_at_quarter`.
- `keeper_hollow_avoids_primed_plate`.
- Mind the persisted GameTest world gotcha in HANDOFF.

**Bestiary page:** existing `foundry_keeper.json`. Stage 5 reveals "cold" (already listed) and the behaviour line
"Douse it at white heat and it cracks."

## Open questions

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Each is the plan's own recommendation or the ladder-wide call in [README.md](README.md#open-questions-for-ian):

- Hollow: it learns the sluices.
- Keeper's Crucible: one per participant (ladder-wide rule).
- The Great Casting copies the current target's tool: the player it is fighting sees it coming.

The questions as the planning pass left them:

1. **Hollow's counter.** (a) It learns the sluices, as above: it counters the mastery plan. (b) Keep the built and
   design-doc "stand still and it pours where you stand", and drop only the untelegraphed leap. (c) Both, which
   breaks rule 6's one counter.
2. **Keeper's Crucible per participant or one per kill.** The fourth slot is per player, so one per kill leaves the
   others needing a #114 refight. (a) One per participant. (b) One per kill, with a Crucible recipe from Scorchsteel
   for the rest.
3. **Whose tool the great cast copies.** (a) The top-damage player's (a reward and a spotlight). (b) The summoner's,
   the player who talked to the Archivist. (c) The current target's, recast at each recast, which is livelier but
   changes shape mid-phase.
