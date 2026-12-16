# The Iron Harrier, Stooping Terror

**Rung / act / level band:** rung 9 (second wave, any order with the Sapper Leviathan and the Crane Foreman) / Act 9 /
levels 75 to 85 (monster level 80). **Fight:** 4 minutes (3.5 for a skilled group, 5 for a scraping win), 2 phases
(3 in Dissonant). **Status:** new (2026-12-03). It takes the Drill Abbot's place: Ian found the old trio flat and
asked for a new one from scratch ([#563](https://github.com/cybersicilian/exilecraft/issues/563)). Model, skin, clips,
effects and its own particles are written ([#2079](https://github.com/cybersicilian/exilecraft/issues/2079)). The
fight is written, not compiled ([#3001](https://github.com/cybersicilian/exilecraft/issues/3001), `boss/harrier/`): the
flight and its lever (climb, stall, tumble, floored, righting, the amber air-back), both phases and Dissonant's burn,
Stoop, Talon Rake, Bomb Run and Carpet, Downbeat, Twin Stoop, Grapnel Drag, Burning Wake, Mast Rake, the iris scene,
merlins, Hollow's spent perch, Stooped On, the loot table, core and trophy talon, and the Windward modifier. The Eyrie
is the structure `exile_frontier:harrier_eyrie` (`tools/structures/harrier_eyrie.py`, one copy under the Tusk Steppe):
the lure is swung at its falconer's post, the lamps are blocks, the iris is `FightBlocks`, and the nets drop under the
third gallery. Away from the Eyrie the lure still calls it under open sky (an operator's fight). Owed: a play check,
the clip re-keys of the animation audit, and drawn faces for the post, the lamps and the net.
**Signature verb:** make it stall. It always climbs after the highest thing it hunts, so get something above its stall
line: it chases the climb until its wings lose the air, and it tumbles out of the sky onto its back.

**Lever (a condition, #1130):** the Harrier stalls when it climbs past its stall line after a quarry above it, unless
it is still getting its air back (below). It never asks how the quarry got up there: a player who climbed the
galleries or the mast, flew on Tinkers wings, rose on a jetpack from a high perch, rode a glider up a heat vent's
updraft, a flying servant or tamed bird, a levitation spell, or a firework rocket bursting above the line (it hunts
bright moving things, the way the order trained it on lures).

## Who it is

The order's eyes were in the sky before its guns were. The Harrier was its scout and its bomber: an ornithopter the
size of a barn, iron-hulled, four sail-wings on brass ribs, flown out of a shaft under the Tusk Steppe on a falconer's
training, to climb after the lure and stoop on what it was shown. Its builders fitted it a stall horn, a reed that
wails when the air runs out under its wings, because it would climb after a lure until it fell. When the order
scattered, its iris roof was shut over it. The Second Starfall streaked across the steppe above, the brightest lure it
had ever seen, and it has been beating at the iris ever since. Ledger margin: "Fly the lure above the red lamps. Then
stand back."

## Summon and arena

- **Where.** The Eyrie, under the Tusk Steppe (the hangar row in the Act 9 plot): a round launch shaft sealed by a Cast
  Lock on its side tunnel until a hangar key opens it. The key is cast from **chiavellite** (Ian, 2026-12-11, #3002):
  two ingots pressed hot in a Create mechanical press give one hangar key (`exile_frontier:hangar_key`), and the lock
  is `exile_frontier:hangar_lock`, the Cast Lock's block under its own id so a Foundry Cast Key does not open it. The
  side tunnel's lock guards the hangar's rooms, not the fight: the lure calls the Harrier from the open deck, so the
  first chiavellite never waits behind a lock it is needed for.
- **Call.** A **lure**: a falconer's lure of brass and Resonance glass pressed round a lit Resonance
  lamp in a Create mechanical press, swung on its line from the deck's falconer's post. The iris groans, the
  Harrier drops from its roost at the top of the shaft, and it swings round the lure once, close enough to feel (100
  ticks, invulnerable; the intro card stamps *The Iron Harrier, Stooping Terror*).
- **Shape.** The shaft is 40 across and 56 deep, walls of eyrie stone (Foundry-stone rules: unbreakable without a
  beyond-tier tool, blast-proof, no vanilla spawns). Its floor, the **mews deck**, is round and plated, with four
  **heat vents** (old engine warmers) that send updrafts up 30 blocks: a glider climbs on them. Three **galleries**
  ring the wall at +12, +24 and +36, each 3 wide, railed, with an alcove (an old roost) every 8 blocks and ladders
  between them at the four points of the compass. Rope **safety nets** hang under the third gallery across the whole
  shaft from phase two on.
- **The stall line.** Four rows of the order's signal lamps ring the wall, at +30, +24, +18 and +12. The row lit red is
  the current stall line. It starts at +30 (just under the third gallery). Each wing whose sail is torn (four wings)
  lowers it one row. While the Harrier is getting its air back after a stall (300 ticks), the lamps blink amber: it
  will not climb past the line, and hunts a high quarry with a stoop instead.
- **Arena rule and anti-cheese.**
  - **Leash.** The fight is live while any player is in the shaft (or, in phase two, inside the rim circle). If none
    is for 200 ticks, it returns to its roost and heals 2% of max health a second to its phase top; the summon is
    spent only on a kill. After the iris breaks it roosts on the launch mast.
  - **Falls.** The galleries are railed. Nothing on the ladder throws a player off it. From phase two the nets under
    the third gallery catch any fall into the shaft (no fall damage) and drop the player onto the gallery.
  - **Pillars.** A player-built perch is a perch like any other (it counts for the stall); its blows break placed
    blocks within 2 blocks, which drop as items.
  - **Outside.** Damage from outside the shaft or the rim circle is refused.
  - **Hollow** seals the side tunnel and, in phase two, rings the rim circle with a soft blue-white Resonance pane.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none.** The shaft is eyrie stone; the nets, ladders
and rails are the fall safety and never touched; its blows break placed blocks within 2 (the rule above). **At rest**
it roosts at the shaft's top, preening its sails, and flakes of rust drift down the shaft. **In the fight** its
downwash blows a ring of dust off the deck or gallery under it, and its shadow runs ahead of each stoop onto where it
will land.

## Model

**Silhouette in one line:** an iron raptor the size of a barn on four beating sail-wings, a hooked ram for a beak, a
glass eye glowing blue through the slit of its brass visor, and a brass stall horn on its back. **Size:** 18 blocks
long from beak to tail, 16 of wingspan, the hull 3 × 3 × 8. The hull's axis rides 3.4 blocks over the entity's
feet, so the folded talons just clear the ground. **GeckoLib**, the wings' beats on their own looping controller
under every move, parts on the sails.

| Bone | Size (blocks) | Pivot | Notes |
| --- | --- | --- | --- |
| `root` > `hull` | 3 × 3 × 8 | the centre of lift | Dark riveted iron, soot round the engine `vents` (blue glow); x pitches the nose, z rolls it |
| `prow` / `beak` | 2.5 × 2.5 × 1.5; beak 1.5 × 1.25 × 3, hooked down | `hull` front | The beak is its ram, polished steel |
| `eye` / `eye_core` | 1.5-block glass dome, the Resonance core inside (glow) | `prow` | It turns to what it hunts |
| `eye_shutter` | a brass visor over the eye, slit across | `prow` top | Shut in flight (the core glows through the slit); lifts (-x) when it is floored |
| `horn` / `horn_bell` | 0.6 × 0.6 × 2.5 brass reed horn on a saddle, the bell aft | `hull` back | The bell flares as it wails |
| `wing_fl` / `fr` (fore), `wing_bl` / `br` (hind) | spar 6.5 long (fore), 5.25 (hind), tapering to a hooked wrist; five ribs 0.25 thick with points past the cloth | the shoulders | Fore and hind pairs beat out of phase like a dragonfly's; +z lowers the l tip, -z the r |
| `sail_<wing>_0..3` | the sailcloth between ribs, 0.2 thick, the trailing edge scalloped like a bat's | each panel's inner rib | Breakable parts; +x lifts the trailing edge as the cloth fills |
| `tail` / `tail_vane_0..4` | five rudder vanes fanned, 4 long | `hull` rear | y spreads them to brake, closes them to dive |
| `talon_l` / `talon_r` / `_claws` | 0.8 × 0.8 × 3 legs, three hooked claws each, every claw on two joints of its own (`_toe_0..2`, `_tip`, 2026-12-16): front and back shut on each other | under the hull | Folded back in flight (rest x 58°); -x throws them forward, +x on the claws clenches |
| `bay_l` / `bay_r` | 1 × 0.1 × 2.5 doors | the belly | Swing open over a bomb run |
| `afterburner` | the blue nozzle under the tail | `hull` stern | Dissonant only: the renderer hides it until it lights |
| `grapnel` > `grapnel_line`, `grapnel_hook` | housing, a 4-block line, a four-fluked hook | the belly, fore | Phase two only (hidden until then); the line's y scale pays it out and the hook comes down with it, full-size |

The r wings and sails wear the l ones' skins and the vanes one skin (`geo_paint`'s `"same"`; 46 bones, 196 cubes).
`bosses.HIDDEN` lists the afterburner and the grapnel, so the self-collision pass leaves them out.

**Texture.** 2× HD skin from palette ramps: dark iron with rivet rows and soot, polished brass ribs and horn, pale
sailcloth with tarred patches and stitched seams, Resonance glass. **Glow:** the eye's core, the engine vents, and in
Dissonant the afterburner wake. **Cracks:** the hull in three stages; each sail panel rents through three stages and
then tears away, baring its ribs.

**Parts.** Hull ×0.5 in flight, ×1.5 floored; eye ×2 floored only (in flight its brass shutter covers it);
sail panels ×1 on their own pools (a wing with all four panels rent counts as torn and lowers the stall line one row);
bomb bay ×1.5 while open; talons ×1.

## Animations

Flight path, speed and the stall state are synced; the wing beat is its own loop whose rate follows the synced
airspeed, so the beat slows visibly as a climb runs out. The action clips key the wings too, beating at cruise or at
their own pace, so they override the loop while they play and never freeze the wings. The entity moves it through the
air (a stoop's dive, a stall's fall, death's long fall: it keeps falling through its death clip); the clips pose it.
One-shots are entity events from 70, transition 0, the shared cut blend.

| Clip | Trigger | Ticks | What moves |
| --- | --- | --- | --- |
| `beat` | loop (own controller) | 12 at cruise | Fore and hind wings out of phase; the tail trims |
| `glide` | synced state | hold | Wings level, a slow rocking |
| `climb` | event 70 | 40 | Nose up in a hard bank, beats quickening from 12 ticks to 7, eye locked upward |
| `stall` | event 71 | 20 | Beats falter, the horn wails, the nose drops, the wings flutter |
| `tumble` | event 72 | 30, held | It falls in a slow spin (the entity turns it), wings flailing, and lands on its back |
| `floored` | event 73, a 40-tick loop | 100 (P1) / 80 (P2) / 60 (P3) | On its back, rocking on its horn: talons kicking, wings beating at the floor, the horn wheezing, the visor up |
| `right` | event 74 | 20 | It heaves over and beats down once |
| `stoop` | event 75 | 24 + 10 | Wings fold back with a rising whistle; a straight dive; a pull-out |
| `rake` | event 76 | 16 + 8 | Talons thrown forward along a gallery |
| `bomb_run` | event 77 | 20 + 60 + 10 | Bay doors clatter open; six bombs drop 10 ticks apart (the carpet drops two at each); the doors shut |
| `downbeat` | event 78 | 20 + 6 | Wings raised high, one huge beat down |
| `iris_ram` | event 79 | 3 × 40 | The set piece (below): up nose-high, wings folded, the hit, falling back; the third bursts through |
| `grapnel` / `grapnel_drag` / `grapnel_reel` | event 80, a loop, then out | 20, 12 a loop, 18 | Phase two: a hooked line drops from the belly, trails and drags, and reels back in |
| `burn` | loop (own controller), Dissonant | 12 | The afterburner flickers |
| `summon`, `death` | 81 / 82 | 100 / 120 | Drop from the roost and swing round the lure; a last stall, the horn, a long fall |

Effects (`iron_harrier.effects.json`): feathers of soot from the vents, canvas threads off a rent sail, sparks on the
beak, bomb smoke, sand and dust under every downbeat, the horn's breath. Its own particles
(`boss_particles/iron_harrier.json`: soot, canvas threads, beak sparks, bomb smoke, flak, dust, the afterburner's blue
flame).

## Attacks

No single hit tops 40%; 40 ticks of grace after any knockdown; two tells in flight at most. Nothing knocks a player
off a gallery or a ladder.

### Phase one: the shaft (100% to 50%, iris shut; about 2 minutes)

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Climb and stall** (the verb) | Whenever a quarry is above the red row and the lamps are not blinking: it turns its eye up and spirals up after it, beats quickening (40 ticks). Passing the line, the horn wails and its beats falter (20 ticks); a crash shadow grows on the deck where it will land | If the quarry is within 4 blocks at the top, a talon rake (30%). Then it tumbles (30 ticks) and lies **floored** on its back where its shadow was, for 100 ticks: hull ×1.5, eye ×2, sails breakable. Then it rights itself with a downbeat and the lamps blink amber for 300 ticks | Put a quarry above the line (climb, fly, glide a vent, or fire a rocket above it). The quarry steps back from the rail at the wail; everyone below steps out of the crash shadow, then piles in | 30% rake; 25% in the shadow |
| **Stoop** | It climbs high and folds its wings with a rising whistle; a shadow ring (radius 2) darkens on its target. 24 ticks | A straight dive through the ring, then a pull-out | Step out of the ring at the whistle | 35% |
| **Talon Rake** | It banks along a gallery, talons thrown forward; a lane drawn along the gallery floor. 16 ticks | It skims the lane, raking | Duck into an alcove or step down the ladder | 30% |
| **Bomb Run** | The bay doors clatter open over one side of the deck; six dust circles (radius 1.5). 20 ticks, then each falls 10 ticks after the last | Six finned bombs (its own projectile) burst in sequence | Off your circle; the order of the circles is the order of the bombs | 20% each |
| **Downbeat** | It hovers over the deck and raises all four wings high, sand lifting under it in a ring (radius 5). 20 ticks | One beat down: a gust and a blow inside the ring | Leave the ring, or stand under a gallery's edge | 20% |

**Torn wings.** Each wing whose four sail panels are rent lowers the stall line one row, so it stalls lower and easier,
and it flies slower. A group that tears the wings on the floor makes every later stall cheaper.

**Transition, the iris (at 50%):** the set piece below. 120 ticks, invulnerable; the rams' debris is its only harm.

### Phase two: open sky (50% to 0%, or to 25% in Dissonant; about 2 minutes)

The iris is open and the fight runs from the deck up to the **rim**, a 40-block circle of steppe round the shaft's
mouth, with the order's **launch mast** on its east side: a 24-high lattice with a caged ladder, a crow's nest at 20,
and a beacon at its top. In open sky the stall line is the beacon (it glows red), and two **heat stacks** on the rim
throw updrafts a glider can climb. Each torn wing lowers the beacon's line 4 blocks. A stall now drops it onto the rim
(or into the shaft, onto the nets' frame, if its quarry was over the mouth), floored for 80 ticks.

| Attack | Tell (visual + sound, ticks) | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Climb and stall** (the verb) | As phase one, against the beacon's line | As phase one; floored 80 ticks | As phase one: the crow's nest with a jetpack, wings, a glider on a heat stack, or a rocket over the beacon | 30% rake; 25% in the shadow |
| **Twin Stoop** | Two whistles, two rings, 20 ticks apart | Two dives on two targets | Out of each ring | 35% each |
| **Bomb Carpet** | The bay doors open on a long pass; two lines of circles. 20 ticks | Twelve bombs in two lines | Between the lines, or off them | 20% each |
| **Grapnel Drag** | A hooked line drops from its belly and trails a lane of furrowed earth ahead of it. 24 ticks | It drags the hook down the lane; a player it catches is pulled 6 blocks along and let go | Off the lane | 25% |
| **Mast Rake** | It circles the mast once with its talons out, the horn sounding a short note. 20 ticks | It rakes the mast's cage at one height band (marked by the cage lighting) | Climb above or below the lit band; the cage holds everyone on the ladder | 25% |

### Phase three, Dissonant only: burn (25% to 0%, about 1 minute)

Its Resonance engine overloads: a blue afterburner lights in its tail and the stall line rises one row (beacon + 6).

| Attack | Tell | Effect | Counterplay | Damage |
| --- | --- | --- | --- | --- |
| **Climb and stall** | As before | As before, floored only 60 ticks, and the crash bursts in a ring the size of its shadow | Out of the shadow, then strike | 30% in the burst |
| **Burning Wake** | The afterburner flares as it dives low | Its path over the ground leaves a lane of blue fire for 100 ticks | Watch where it flies and keep off its wake | 10% a second |
| **Twin Stoop** | As phase two | As phase two | As phase two | 35% each |
| **Bomb Carpet** | As phase two | As phase two, with its wake across one line | As phase two | 20% each |

## The memorable moment

**The iris.** At 50% the Harrier climbs the whole shaft in one spiral, the horn silent, and rams the iron iris roof.
The shaft booms; debris rains on marked circles on the galleries and the deck. It falls back, climbs, and rams again;
the iris buckles and light shows round its petals. On the third ram the petals tear open and fold back, and steppe
daylight floods down the shaft for the first time since the order shut it. The Harrier bursts out with its horn
screaming, the wind howls in, the safety nets drop across the shaft under the third gallery, and the ladders' hatches
to the rim bang open. Everyone goes up after it into the open sky. Built as an `ArenaScene`: three `iris_ram` cycles
with their debris marks, the iris as `FightBlocks` (restored on reset or death), the nets and hatches as structure
toggles, then phase two.

## Difficulty and fairness

**A first attempt.** The group fights it from the deck, dodging stoops and bombs and plinking at an iron hull that
shrugs off damage. Someone climbs to the third gallery to get closer, and the Harrier climbs after them, wails and
falls out of the sky, and the group learns its verb by accident (often under the crash shadow). In phase two the open
sky is disorienting: the twin stoops and the bomb carpet catch players still crossing the rim, and the mast's climbers
learn the cage bands the hard way. A typical first wipe is early in phase two.

**Mastery.** One player owns the stall (a climber, a winged player, or anyone with rockets) and the rest wait at the
crash shadow's edge; each stall is 100 ticks of ×1.5 hull and ×2 eye, and the group tears the wings while it is down so
that each later stall is lower and cheaper. In phase two they rotate the quarry between the crow's nest and the heat
stacks so the Hollow counter never bites. That group finishes in about three and a half minutes.

**Why each death reads as the player's own.** Every dive has its whistle and its ring; every stall has its wail and its
crash shadow; the red row of lamps always shows where the stall line is, and amber blinking always means it will not
climb. Nothing throws a player off a ledge or a ladder; the nets catch any fall into the shaft. Hitboxes are the drawn
hull, wings and talons.

**The hardest combination and its way out.** Phase two (or three): a twin stoop, a bomb carpet laid across the rim,
the quarry on the mast. The way out is fixed by rule: no bomb circle lies on a stoop ring, a stoop never targets a
player on the ladder, and the `AttackDirector` holds a third tell. Below, step between the carpet's lines; above, keep
climbing out of the lit band.

**Scaling.** Health: base 600 (solo) before level scaling, ×(1 + 0.75 × (players − 1)); armour 18, no knockback. One
player: floored windows last 140 ticks, the lamps blink amber for 200, bomb runs drop four. Eight players: three
merlins, stoops in threes, a bomb carpet of three lines, and it stalls only once every 400 ticks.

## Adds

**Merlins** (phase two, cap 3): crow-sized brass ornithopters it launches from its bay to harry whoever is climbing.
They peck (8%) and hover in front of a climber's face; one hit downs one. Model: a 10 × 4 × 8 px bird with flapping
tin wings. They are also this eyrie's hangar muster (Act 9 plot), a flock that raids the nearest town.

## Resonance modes

**Dissonant:** phase three at 25% (burn, above), and Adrenaline is on. Dissonant-only Tinkers modifier: **Windward**
(chestplates and wings): climbing in flight or on a glider's updraft is 25% faster. Drops only from a Dissonant or
Hollow kill.

**Hollow counter: perch in the same place twice and it stoops on the perch instead.** If the last two stalls were drawn
by a quarry on the same perch (a gallery section, the crow's nest, one heat stack), the next quarry there draws a stoop,
not a climb. Move the lure.

## Drops

| Drop | First kill | Repeat |
| --- | --- | --- |
| Harrier Core (goes into the Stellar Cannon's frame, Ian's card 2026-12-05 on #563) | One per player present | One |
| Trophy part: **Harrier's talon**, a hooked iron scythe blade with its own model | One | Never |
| **Chiavellite** ingots (`exile_frontier:chiavellite_ingot`), its Tinkers material | 8 | 3-5 |
| Apotheosis gem at the boss's level (ancient-eligible at 75+) | One per player, epic or better | One, rolled |
| Exile Core coins | 2 diamond beads per player | 1 diamond bead |
| Windward modifier (Dissonant and Hollow only) | One | One, 25% chance |

No finished gear. The falconer's post takes a new lure for a repeat.

**Its Tinkers material is chiavellite** (Ian, 2026-12-11, #3002; engine bronze, the old third metal, was cut,
DESIGN-CALLS C8). The order's key metal, a pale key-brass cut for the Harrier's control linkage and for every lock on
its hangars. Head, handle and binding (`exile_tinkers:chiavellite`, tier 4; head 1350 durability, 12 attack, 8 mining
speed, netherite tier). It is never melted, so it has no smeltery fluid: it is forged at a seething blaze on the steel
anvil. One trait, **Passkey**: the tool used on a lock turns it. An iron door or trapdoor swings, and a Cast Lock or a
hangar lock opens with no key spent, for 25 durability a lock (`#exile_tinkers:passkey_locks`, `modifier/Passkey`).

## Sound

| Event | What it is like |
| --- | --- |
| `boss.iron_harrier.beat` | Canvas thumping on brass ribs, a slow heavy rhythm that speeds with the climb |
| `boss.iron_harrier.engine` | A Resonance hum with a mechanical whirr under it |
| `boss.iron_harrier.climb` | Beats quickening, a rising engine note |
| `boss.iron_harrier.stall_horn` | A reed horn's wail, long and falling: the one sound everyone learns |
| `boss.iron_harrier.tumble` / `crash` | Wind roaring past a spinning hull; an iron crash and sand |
| `boss.iron_harrier.floored` | Talons scraping plate, wings slapping, the horn wheezing |
| `boss.iron_harrier.stoop` | A whistle rising to a shriek, then a whoosh |
| `boss.iron_harrier.rake` | Iron talons on stone |
| `boss.iron_harrier.bay` / `bomb` | Bay doors clattering; a falling whine and a sharp burst |
| `boss.iron_harrier.downbeat` | One huge thump of air |
| `boss.iron_harrier.iris` | An iron boom, a groan, then tearing metal and wind |
| `boss.iron_harrier.grapnel` | A line paying out; a hook dragging through earth |
| `boss.iron_harrier.afterburner` | A roaring blue burn |
| `boss.iron_harrier.death` | One last climb, the horn's longest wail, a long fall and silence |

## Build plan

**Classes (Exile Frontier, `boss/harrier/`):**
- `IronHarrierEntity` (`FrontierBoss`, `PartedBoss`, a flying mob): phase, flight path and airspeed, the stall state,
  damage routing, leash and reset; death sets `boss/iron_harrier` and calls `Resonance.bossFell`.
- `HarrierFlight`: the flight model (cruise, climb, stoop, glide), the stall line and its rows, the air-back cooldown,
  and the stall test (the lever): one place answers "is it stalling?".
- `boss/HeightQuarry` (shared): what it hunts and which is highest (players, servants, tamed flyers, firework
  rockets in flight).
- `HarrierMoves`: the attacks as `windup` tells with `GroundMark` and `GroundLane`, admitted by the `AttackDirector`.
- `HarrierBombShot` (`BossShot`, its own model), `MerlinEntity`.
- `FalconersLureItem`, `FalconersPostBlock` (summon).
- Client: `IronHarrierGeoModel` drives the beat rate from airspeed and hides rent sail panels by stage.

**Data:** entity types, sounds, lang (name, epithet, defeat and finisher lines), loot table, the lure recipe, the
Eyrie structure under the Tusk Steppe with its galleries, lamps, vents, iris, nets and the rim's mast and heat stacks
(worldgen thread), eyrie stone, signal lamp block (red, amber, dark), bestiary page, particle set, the finisher row
(Stooped On, [finishers.md](finishers.md)).

**Reused:** `FrontierBoss`, `BossArena`, `GroundMark` and its lanes, `AttackDirector`, `BossParts` (sails on their own
pools, the stall line read from torn wings), `FightBlocks` (the iris, debris), `BossFinisher`, `BossParticles`, the
intro card, Exile Core's glider updrafts (the heat vents and stacks are updraft sources).

**Should become shared:** **Quarry by height**: a boss that picks the highest of what it hunts, including thrown and
flown lures. The Prism Choir's Solo (aimed at anyone more than 3 blocks up) needs the same read.

**GameTests:**
- A player above the red row draws a climb and a stall; while the lamps blink amber, a high player draws a stoop.
- A firework rocket bursting above the line draws a climb with no player up there.
- Floored lasts 100 / 80 / 60 ticks by phase; the eye takes ×2 only while floored.
- Tearing all four panels of a wing lowers the stall line one row (one 4-block step in phase two).
- No attack moves a player on a gallery past its rail or off a ladder; the nets catch a fall into the shaft.
- The iris scene is invulnerable for 120 ticks; debris lands only on its marks.
- No bomb circle lies on a stoop ring; a stoop never targets a player on the ladder.
- An ally drawing a climb frees a player held by Stooped On.
- Hollow: two stalls drawn from one perch make the next quarry there draw a stoop.
- No player in the arena for 200 ticks: it roosts, heals to its phase top, and the iris and debris restore.

**Bestiary page:** the Iron Harrier, *Tormentum accipitrinum* (the hawk-like engine), in the scholarly voice: the
lure, the stall horn, the falconer's training it never unlearned.

**For the Concord Engine re-plan** (Ian: the three combine into one boss, plan 25): the Harrier perches on the Crane
Foreman's mast as its spotter, and when the coupled engine is broken apart it is the last part to fly.

## Open questions

1. **A material for its slot.** Settled: chiavellite (Ian, 2026-12-11, #3002; § Drops). Its verb, stats and the
   press recipe for the key are agent defaults (DESIGN-CALLS § Chiavellite).
