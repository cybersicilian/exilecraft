# Body animation: Punchy! and Punchy! Moves

Ian, 2026-12-08: "With punchy, we'll need to fan out and season the animation improvements across all systems."

Two client mods animate the player: **Punchy!** (first person: hands, held items) and **Punchy! Moves** (third person:
whole body, a framing camera, emotes, faces). Moves ships no clips; **Fluid & Foolish** (a resource pack) is its
base set. Ours season every Exile system on top of that base, so a forge strike, a reload, a ladle stir or a
vampire's feed reads on the body.

## How a system asks for animation

Systems never name an animation mod. They call `com.cybersicilian.exile_core.anim.Moves` (Exile Core, client side):

- `Moves.moment("forge/hammer_strike")`: a one-off beat of an action.
- `Moves.condition("station/at_anvil", true)` ... `false`: a state that holds (working a station, carrying, a form).
- `Moves.play("emote/bow")`: a named clip, for actions with no moment of their own.

Names are `exile:<system>/<beat>`. A clip asked for by `Moves.play("hands/ledger_shut")` is the clip named
`exile.hands.ledger_shut` (namespace, then the path, `/` as `.`); clip names are global text in Punchy!, so
every lane names its clips `exile.<lane>.<beat>`, the same name in first and third person. With no adapter installed every call does nothing. The Punchy adapter
(`compat/punchy`, lane 1 below) installs the sink and forwards to `punchy.api.PunchyApi` (moments, conditions,
`playClip`; Moves' third-person clip call where the API offers one). Server-side actions reach the client by the
feedback packet the system already sends (sound, particles, a panel update); add the `Moves` call there.

## Where clips and rules live

Everything is in Exile Core's resources (a mod jar is a resource pack), one folder and one rule file per lane,
so lanes never edit each other's files:

| What | Path |
|---|---|
| First-person clips | `assets/exile/punchy/animations/<lane>/*.json` |
| First-person rules | `assets/exile/punchy_rules/<lane>.json` (`{"rules": [...]}`: `kind`, `conditions`, `moments`, `camera_kicks`; rules cannot bind clips) |
| First-person compat | `assets/punchy/compat/exile_<lane>.json`: item groups (`match` by `tags`/`items`), `customAnimation` (attack, mining, useItem, eating, drinking, `triggerable` with `"on": "exile:..."`), `betterCombat` `melee_combo`. Punchy! reads compat only under `assets/punchy/` or `assets/minecraft/`, never the `exile` namespace |
| Third-person clips | `assets/punchy_moves/animations/exile/<lane>/*.json` (later path wins over Fluid & Foolish's same-named clip) |
| Third-person compat | `assets/punchy_moves/compat/exile_<lane>.json` (`"format_version": 2`; one error drops the whole file). Groups are Moves' fixed names (PICKAXE, SWORD, CONSUMABLE, ...) chosen by vanilla tags; anything else goes under `items` by exact id. Moves cannot hear `exile:` moments or conditions. Moves' only Java API is `punchymoves.api.client.AnimationIntent` (`register(player -> Kind)`, Kind `UNSPECIFIED`/`BASE_MOVEMENT`/`SPECIAL_ACTION`): it tells Moves to yield to another animator and plays no clips (checked in the 1.1 jar) |
| Faces | `assets/punchy_moves/faces/looks/exile_*`, `shapes/exile_*` |

Clips are Bedrock `"format_version": "1.8.0"` keyframes; Punchy! Studio (F6, Ctrl+E) exports them, and its
Blockbench rig export takes the look kit's species bodies.

## Rules every clip follows

- **Verbs, readable from afar:** the clip shows the action's own motion (strike, stir, crank, chamber), with a
  wind-up before any blow, as the boss rule asks of bosses.
- **Body follows species:** third-person clips play on the species' body (`Wearer`, the look kit); a clip that
  only fits a human proportion is wrong. Check tall, short and tailed bodies.
- **Diegetic:** no clip replaces a panel or tell; it adds weight to one.
- **Seasoned, not loud:** short clips, small sway; Fluid & Foolish's idles stay the base.
- **Cheap:** no per-tick allocation in callers; a moment is one call at the beat.
- **Multiplayer:** see "Who sees what" below: a clip others should see must ride state the server already shares.

## Who sees what (#2883, from the Punchy! wiki, 2026-12-09)

- **First person (Punchy!)** is only ever your own view. Nothing is sent to the server.
- **Third person (Moves)** is a client mod and sends nothing either. Each client poses every player it can see, with
  its own packs, from what the game already shares: the held item, swinging, using an item (eating, drinking, a bow
  drawn), sneaking, swimming, riding. The pack ships Moves and Exile Core to everyone, so all players see each
  other's held-item clips. Better Combat supplies the third-person swing, including the attack's
  handedness, wind-up and recovery. Punchy! animates the local first-person grip.
- **Combat takes priority over work.** On player join, `CombatPose` exposes Better Combat's existing attack
  layer under `bettercombat:attack` when that key is free. playerAnimator still ticks one layer at priority
  2000. A live attack, an Exile technique, blocking or drawing a ranged weapon cancels that player's station
  stroke. A new stroke needs a fresh beat. Entity IDs reused after a respawn carry no pose across.
- **`Moves.moment`, `condition` and `play` are local.** They animate your own first-person hands; other players
  never see them, and Moves (third person) cannot hear them. A beat others must see (a forge strike, a ladle stir)
  has to show as shared state (a swing, item use, a pose) or come from a server packet to watchers.
- **Work beats are seen by everyone near (#2893).** The server sends each station stroke to watchers within 48 blocks
  (`anim/Beats`), every client keeps it (`BeatsClient`), and every body drawn on `PlayerModel` (players and
  townsfolk alike) plays the clip through `WorkPose` (`mixin/anim/WorkPoseMixin`, after the model's own pose). While
  the clip runs, `compat/punchy/MovesYield` answers Moves' `AnimationIntent` with `SPECIAL_ACTION`, so Moves steps
  aside for that player and our pose is the one drawn. Moves is reached by reflection: if its API changes shape, the
  log says so and the clip still adds to Moves' pose. Held states (carrying, a barrow, a rope) stay local; they show
  to others only through Moves' own walk.

## Lane 1: hands (done unbuilt, 2026-12-09)

| Held | First person (`exile.hands.*`) | Third person (Moves) |
|---|---|---|
| Pickaxes (`#minecraft:pickaxes`, Tinkers pickaxe, sledge, vein hammer, pickadze, war pick) | overhand strikes `pick_swing_1/2`, mining `pick_mine` | `pick_mine` (Tinkers ids) |
| Axes (`#minecraft:axes`, hand axe, broad axe, minotaur axe) | `axe_chop`, felling `axe_fell` | `axe_fell` |
| Shovels (`#minecraft:shovels`, mattock, excavator, melting pan) | two-hand `shovel_dig` | `shovel_dig` |
| Hoes (`#minecraft:hoes`, kama, scythe) | `hoe_till` on use | Fluid & Foolish |
| Blades (`#minecraft:swords`, sword, dagger, cleaver, swasher) | `blade_cut_1/2`, `blade_thrust`; Better Combat `melee_combo` | Better Combat's own |
| Flasks and draughts | `flask_raise`, `flask_swig`, `flask_lower` | `flask_swig` |
| Coatings | `coat_rub` (on the blade in the other hand) | Fluid & Foolish |
| Drinks (`#c:drinks`) | `flask_raise`, `sip`, `flask_lower` | Fluid & Foolish |
| The Ledger (a screen, not an item) | condition `exile:ledger/open`; `ledger_shut` on close (`compat/punchy/LedgerHands`) | none |

Code: `compat/punchy/PunchySetup` (client setup, behind `ModList`), `PunchySink` (the API calls). Rules give
Tinkers tools, brews, `#c:foods` and `#c:drinks` their Punchy! kinds. Not Enough Animations is cut: Moves poses
the same arms (DESIGN-CALLS, "Not Enough Animations cut").

## Lane 2: work and crafting (written unbuilt, 2026-12-09, #2884)

Work is decided on the server (a stroke counts or is refused), so its beat travels as one packet, `anim/Beats`
(`work_beat`: entity, verb, station family), to every client within 48 blocks. Your own client turns it into the
moment `exile:work/<verb>` and holds `exile:work/at_<family>` until 3 s pass with no beat (`anim/client/BeatsClient`).
Every client keeps everyone's last beat, and townsfolk play it: `FolkRenderer` draws folk on `anim/client/WorkingModel`,
whose `WorkPose` plays the same third-person clip file Moves reads (`anim/client/Clips`, a small Bedrock sampler). So
an artisan at work strikes, stirs and cranks with the player's own clips, and watching them (Watchers) reads. Players
and townsfolk call one line, `Beats.beat(worker, verb, family)`, where the station already plays its stroke's sound.

**Tool Animations Paused** (#3838). `WorkBeat.animationsEnabled()` is off. Both cameras use the normal
held models. The work clips, paired grips, rod bending and drill poses below remain available for later.
Rebuild and restart after changing the switch because the drill registers its hand renderer at startup.

Held tools share the body's beat. `HeldTool.capture` matches the tool in either hand when the beat arrives.
Only first- and third-person hand views move. The clip duration sets the clock, and combat interrupts both poses.
For a rigid tool, match its tag in `HeldTool.matches` and check `stroke` against the clip's contact frame.

With an empty offhand, `TwoHandedTool` picks a grip from the tool and the action. `ToolGrip` places
the model and both wrists together. The sketching hand follows the quill's transform while the
support hand holds the book still. The assay kit, flint and steel, mortar, drill, bellows, roller,
sextant and theodolite also attach the working wrist to the moving part. The sifter, paddle, file,
long handles, nets and heavy vessels move as a unit. A milking hand works above the held pail.
Loose quills, spoons, scoops, hammerstones and other small tools retain their single-hand strokes.
Run `ToolGripTest` to check mirrored reach, hand separation and contact with the quill.

The first-person pass draws the player's sleeves. Third person aims both arms from the shoulders.
Keep the one-handed path for an occupied offhand. Check the work stroke facing both toward and away
from spawn, since the hand stack includes camera rotation. The core dev client needs `-PwithMagic`
for Ars Nouveau GameTest registration.

For articulated tools, `HeldToolMixin` passes the active item's render layers to `ToolParts`. It extrudes the visible
pixels of each 16×16 sprite into sections and reuses them until resource reload or cache eviction. `ToolJoint`
assigns sections in sprite coordinates with the origin at top left. Tongs and cutters cross at the pivot.
The shears flex around the heel on both snips. The bellows nozzle stays fixed while the boards rotate and
the five leather bands overlap. Recheck the hinge and leather boundaries when changing the art. Other
resolutions use the original item draw. Test both hands, a repeated stroke, switching away and the inventory.

Use `ToolMechanism` for a piece moving independently of a base. Its `backing` selects a texel from the same
sprite to fill the surface uncovered by the piece. The mortar rim sits above the pestle on both faces.
Loading raises the pestle and grinding sweeps it around the bowl. A held bow drill follows the draw cycle
and instruments follow the player's view or the sun. The baking mat sends a kneading beat only when its
recipe matches. The roller uses the original 3D barrel and handles, with travel tied to the barrel radius.
Run `ToolMechanismTest` and `ToolJointTest` when changing part boundaries, pivots or stroke timing.

The verbs are motions, not stations (`anim/WorkBeat`), so a new station picks one and needs no clip of its own. A step
file's `action` maps to a verb (`WorkBeat.of(StepProcess.Action)`), and a workshop appliance's verb comes from its
domain (`WorkBeat.forWorkshop`). The clips are `exile.work.<verb>`, written by `tools/anim/work_clips.py` from one table:
the third-person files in `punchy_moves/animations/exile/work/`, the first-person ones in
`exile/punchy/animations/work/`, played at the beat by `Moves.play("work/<verb>")` (the adapter's direct path to
`PunchyApi.playClip`), camera kicks on the hard blows in `exile/punchy_rules/work.json`. Rotations only, every blow wound up, legs barely moving, so tall, short and
tailed bodies bend them alike. `--check` fails when the files drift from the table.

| Station or verb | Where the beat is sent | Moment (`exile:work/...`) | Held (`at_...`) | Clip |
|---|---|---|---|---|
| Crafting stump, workbench, engineering bench, grand assembly table | a craft (player `CraftingStumpBlockEntity.craft`, worker `StumpWork`), a tray stroke (`TrayWork`) | `tap` | `joinery` | mallet taps at bench height |
| Prep table (grid) | the same | `knead` | `kitchen` | heel-of-hand presses |
| Prep table handwork | `Handwork.work`, by tool | `grind` (pestle), `cut` (knife), `knead` (pin) | `kitchen` | pestle circles, knife draw, presses |
| Cook's Table kitchen | `CooksTableBlockEntity.stroke` (dish started) | `stir` | `kitchen` | paddle round the pot |
| In-world vessels (pot, keg, kettle, barrel, stove) | `HandFed.use` stir | `stir` | `kitchen` | the same |
| Arcana bench | its craft | `inscribe` | `arcana` | stylus strokes, head down |
| Workshop appliances (lab: leaching tub, roasting hearth, retort, cupel; apothecary; carpenter; textile; study) | `ApplianceBlockEntity.stroke` | by domain: lab and kitchen `stir`, apothecary `grind`, carpenter and joinery `saw`, textile `weave`, arcana `inscribe` | the domain | as named |
| Anvil (forge draw) | `WorkpieceBlockEntity.blow` | `strike` | `smithy` | overhead wind-up, the blow, rebound; camera kick |
| Quench trough | `ForgeEvents.quench` | `quench` | `smithy` | tongs up, plunge, hold; kick |
| Assembly bench | `AssemblyBlockEntity.strike` | `strike` | `smithy` | the same blow |
| Gunsmith's vise (seat, mend) | `ViseBlockEntity.strike` | `strike` | `smithy` | the same blow |
| Bench vise | `BenchViseBlock.file`, `draw` | `file`, `pull` | `smithy` | file pushes; a heave back |
| Drawing bench | `DrawingBenchBlockEntity.stroke` | `crank` | `smithy` | crank circles |
| Blast furnace bellows | `BlastFurnaceBlockEntity.pump` | `pump` | `smithy` | both hands close the bellows |
| Fletching table | `Fletching.fletch` | `bind` | `fletching` | hands wrap the shaft |
| Knapping | `KnapSurfaceBlockEntity.strike` | `strike` | `knapping` | the hammerstone blow |
| Kiln hatch, pit kiln | `ignite` | `light` | `kiln` | crouch, strike the igniter |
| Spalling stone, rocker box, crank stamp mill | `strike`, `rock`, `stroke` | `strike`, `rock`, `crank` | `dressing` | blow; cradle rocked; crank |
| Sawhorse, crank sawmill | `saw`, `stroke` | `saw`, `crank` | `lumber` | push and draw; crank |
| Mason's table, crank stone saw | `chisel`, `stroke` | `tap`, `crank` | `masonry` | chisel taps; crank |
| Multiblock control plates (every `MachinePanelScreen`) | the panel opens, on the client | `plate` | `plate` while open | a hand to the plate, a lean in to read |
| Farming | `anim/FieldBeats`: a hoe tills, a bush or crop is placed | `till`, `sow` | `farm` | two-hand hoe chop; seed scattered |
| Husbandry | `FieldBeats`: shears on a ready flank, bucket or pail on a cow or goat; `GiltBrushing` | `shear`, `milk`, `brush` | `husbandry` | shear snips; crouched milking; brush strokes |
| Bug catching | `CritterNet.take` | `net` | `field` | wide net sweep |
| Rockhounding | `SpecimenModifier` (a specimen drops) | `examine` | `field` | the find lifted and turned in the light |
| Step-file actions (load, take) | for step-driven work (`WorkBeat.of`) | `lay`, `take` | the family | set down; lift off |
| Loom (textile tier 1) | not yet: Chipped's loom table keeps its menu until #2135 | `weave` | `textile` | shuttle thrown, beater pulled |
| Lapidary wheel | not built (#683) | `grind` | `gemcutting` | the pestle circle serves until it is |

Other watchers see a player's beat on their body too: `WorkPose` plays on every `PlayerModel`, and Moves yields while
it runs (§ Who sees what, #2893; unbuilt and not yet seen with two clients). The
alchemy cauldron's paddle and ladle (`AlchemistCauldronBlock`, another session's file today), carving (a held stroke,
not a beat) and the trip-hammer forge (it strikes for you) have no beat yet.

## Lane 3: combat and magic (written unbuilt, 2026-12-09, #2885)

Clips are `exile.combat.<beat>`, written by `tools/anim/gen_combat_clips.py` (rotations only, a pixel of root drop at
most, so every species' rig bends them alike). Moment = one beat; held = a condition that plays while it holds.

| Beat (`exile:combat/...`) | Kind | Fired by | First person (Punchy!) | Third person (Moves, seen by all) |
|---|---|---|---|---|
| `gun_held` | held | NTGL gun in either hand (`NtglMoves`) | none | `pose` on every `cgs:` gun |
| `gun_aim` | held | NTGL sights up (`AimingHandler.isAiming`) | `gun_aim` | none (local) |
| `aim_shaky` / `aim_unsteady` | held | readied weapon's spread by skill, `AimSpread` ≥ 3.5° / ≥ 1° (`CombatMoves`; guns only aimed, Hold Breath steady) | sway clips | none (local) |
| `gun_fire` | moment | `GunFireEvent.Post` on the client | recoil clip + camera kick | none (local) |
| `gun_reload`, `gun_reloading`, `gun_chamber` | moment, held, moment | NTGL `ClientReloadHandler` start, while, end with gun still held | reload, loop, chamber | `ReloadPose` samples all three from NTGL’s synced hand flags, mirrored for the left arm |
| `gun_jam` | moment | the misfire click (`block.dispenser.fail`) at you with a gun in hand (GunWear, Percussion Lock) | jam clip + kick | none (local) |
| `bow_nock`, `bow_draw`, `bow_loose` | moment, held, moment | bow use starts, holds, ends at power ≥ 0.1 (`CombatMoves`) | nock, draw, loose | `useitem` on the bow: `bow_draw` |
| `crossbow_crank`, `crossbow_latch`, `crossbow_loose` | held, moment, moment | crossbow charging, charged, shot on click | crank, latch, loose | `crossbow`: `crossbow_crank` |
| `throw_windup`, `throw_release` | held, moment | trident at ≥ 10 ticks or javelin at ≥ 11 ticks | cock, release | `trident`: `throw_windup` |
| `throw_flick` | moment | a throwable used (snowball, egg, pearl, splash potions, wind charge) | flick | `throwable` |
| `shield_brace`, `shield_raised`, `shield_jolt` | moment, held, moment | shield raised, held, a blocked blow's clang | brace, hold, jolt | `shield_pose`: `shield_raised` |
| `spell_windup`, `spell_charge`, `spell_channel`, `spell_release` | moment, held, held, moment | Iron's client cast state: start, long cast, continuous cast, end (`IronsCastMoves`); `spell_cast` holds the whole cast | gather, charge, channel, push | Iron's own cast poses |
| `technique_windup` | moment | an Exile technique starts on you (`TechniqueClient`) | weight shift | the technique's own playerAnimator clip |
| `werewolf_transform`, `werewolf_form`, `werewolf_revert` | moment, held, moment | Werewolves' form read by name (`AfflictionMoves`) | turn, hunch, turn back | Werewolves' own model |
| `howl`, `feed_bite`, `feeding` | moment, moment, held | the howl and bite sounds; Vampirism's feed progress read by name | howl, bite, feed | none (local) |
| Better Combat attacks | Timed attack | Native animation | Punchy! blade combo | Better Combat through playerAnimator |

`assets/punchy/compat/exile_combat.json` binds first-person clips. `assets/exile/punchy_rules/combat.json`
defines camera kicks. `assets/punchy_moves/compat/exile_combat.json` binds held items.
`exile_combat_melee.json` declares the format only. The older replacement clips remain available for
resource packs. The pack leaves the player's F7 choices alone.

For Tinkers, the third-person held clips use the pack's `use_item` action. Keep the war pick's mining
and crossbow actions together. When adding a launcher, follow the modifiable ranged tags through
artefacts and spoils and check both compat files. Ordinary bows use native charge for Hold Breath and
Deadeye and native velocity for the Arc Shot estimate. A full draw starts Barrage's ten-tick clock.
The bow handles ammunition and wear on every release. Delegated bows and ballistas keep their own release.

Check a slow and a fast longbow with and without Draw. Compare the reticle and sway at full draw, then
hold for twenty ticks with one arrow. Confirm one paid shot, no second shot and no free shot on release.
Try a repeater in the offhand, then interrupt a reload by changing slots. Try a war pick on stone and
on a target. Confirm that Whirling never flashes a throw and that a shield raises once.

Check a cleaver, dagger, spear and empty hand on the acting client and a second client. Start at a workbench,
switch to an attack mid-stroke, feint, then start a new stroke. Confirm one visible contact per hit, the
same hand on both clients, no returning work stroke and no lost held tool. Repeat with a technique and after
respawn. Test with the installed animation pack enabled and disabled.

## Lane 4: moving and living (written unbuilt, 2026-12-09, #2886)

Written by `tools/anim/living_clips.py`, which also checks every clip on the look kit's four bodies: tall (Jotnar,
scale 1.25), short (Pipkin, 0.5), tailed (Kobold: body pitch 30° at most, so the tail clears the ground and the seat) and
legless (Coilkin, Mantlefolk: every clip reads from the upper body, since no legs are drawn). Rotations only, no hand
brought into the face (a big-headed build swallows it). Moves can't hear `exile:` names, so third person comes from
Moves' own riding, seat, climbing and swimming actions and the emote wheel, which everyone sees. Our held states
(carrying, a barrow, a rope, a pod) are local conditions until #2893 gives them a shared state.

| What | Fired by | First person (Punchy!, `exile_living_*`) | Third person (Moves, `exile.living.*`) |
|---|---|---|---|
| Boats and rafts | Moves `passenger_state` (`minecraft:*boat`, `*raft`) | none | `row_rest`, rowing `row` |
| Cart bench (supply, animal cart) | Moves `passenger_state`, camera pulled back to show the cart | none | `cart_bench`, `cart_bench_jolt` |
| Horses, donkeys, mules, camels, llamas | Moves `mount_state` | none | `saddle_rest`, `saddle` |
| Seats (`*:seat`, `*:chair`, `*:bench`, `*:stool`) | Moves `sitting_state` | none | `seat`, idle `seat_breathe` |
| Ladders, vines, ropes | Moves `climbing` (vertical_delta clock) | `rope_grab` on `living/rope_grab` (rope = `#exile:living/ropes`) | `climbing`, hand over hand |
| Swimming, treading water | Moves `swimming` | `splash_in` on entering, only slower than a dive (below) | `swim_surface`, `swim_under`, `treading` |
| A long fall into water or lava | Dive in (both sides, through playerAnimator, so everyone sees it): falling faster than its `triggerSensitivity` (0.615 blocks a tick, about a three-block drop) over fluid at least `triggerDepth` (2) deep | none: `LivingMoves` skips `splash_in` when Dive in is loaded and the entry is that fast (#2899) | Dive in's `dive`, `lava_dive` |
| Wheelbarrow, hand cart | `CartControls` use (`living/take_hold`, sneak-use `living/tip_barrow`); held `living/pushing_barrow`, `pulling_cart`, `hauling_heavy` (load ≥ ½) | `take_hold`, `tip_barrow` + camera kicks | Moves' walk (#2893) |
| Carrying (Carry On) | held `living/carrying`, `carrying_heavy` (Core's weight class, or a creature); `living/lift`, `set_down` | `lift`, `set_down` + kicks | Moves' walk (#2893) |
| Sleeping, Wake Hall pod | held `living/sleeping`, `in_pod` (`exile_frontier:cryopod`); `living/wake`, `pod_step_out` | `wake`, `pod_step_out` | vanilla poses |
| Riding in general | `living/mount`, `living/dismount`, held `riding_mount`, `riding_cart`, `in_boat`, `rowing`, `sitting` | none | as above |
| Greetings (Companies: fellows, houses) | the emote wheel (C) | none | `wave`, `bow`, `salute`, `hand_on_heart`, `beckon`, `cheer`, `shrug`, `point` |

Faces (`faces/looks/exile_*`): `exile_greet`, `exile_proud`, `exile_focus`, `exile_strain`, `exile_drowsy`, `exile_doze`
for the beats, and the species' eyes `exile_eyes_slit` / `round` / `bar` / `beady` over shapes `exile_slit`,
`exile_round`, `exile_bar`, `exile_beady` (grids for the 2x1, 2x2 and 3x2 eyes the look kit paints on face row 4, where
Moves' finder reads them). Which species wears which eyes needs a per-player face pick the adapter doesn't make yet.

Camera: `pack/config/punchy_moves/camera.json`: framed a little nearer the middle and further back than Moves'
defaults (`horizontal` 0.95, `vertical` 0, `depth` 3.2), so a Jotnar or a cart fits; orbit has no settings (B).
Code: `anim/client/LivingMoves` (client tick, edge-only calls), `compat/client/CarryOnPeek`,
`compat/astikor/client/DrawnPeek` (every half second, behind `ModList`).

## Lanes

| Lane | Owns | Issue |
|---|---|---|
| 1. Adapter and hands | `compat/punchy/` (Java adapter, `compileOnly` Punchy API), `punchy_rules/hands.json`, first-person rules for Tinkers tools and weapons (Better Combat `melee_combo`), food, drink, alchemy flasks; Not Enough Animations' overlap | [#2883](https://github.com/cybersicilian/exilecraft/issues/2883) |
| 2. Work and crafting | stations, multiblock control plates, kitchen, chemistry bench, gem cutting, smithing, farming and husbandry verbs, NPC artisans (same clips on folk) | [#2884](https://github.com/cybersicilian/exilecraft/issues/2884) |
| 3. Combat and magic | guns (aim by skill, recoil, reload, chamber), bows and throws, spells, shields, Vampirism and Werewolves forms and feeds | [#2885](https://github.com/cybersicilian/exilecraft/issues/2885) |
| 4. Moving and living | vehicles, riding, climbing, swimming, carrying, sleeping, sitting, emotes and faces by species, Companies' greetings | [#2886](https://github.com/cybersicilian/exilecraft/issues/2886) |
