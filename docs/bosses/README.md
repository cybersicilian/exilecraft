# Boss plans

This folder holds one plan per boss on Exilecraft's ladder, from the Tolling Ring to the Archon. Every plan follows
[BRIEF.md](BRIEF.md): where the roster comes from, the eleven rules (ours not borrowed, one signature verb, a set
piece, fair from the player's side, no cheese, Resonance modes, box models, server-driven animation, the pack's drop
rules, four players scaled, planning only), and the section order. This README is the index and the cross-boss
review: the ladder at a glance, the collisions found and who fixes them, the primitives worth building once, a build
order, and every open question for Ian. Reviewed 2026-11-29, first planning pass. Every boss's bar epithet (the *Molten
Tyrant*) is in [epithets.md](epithets.md). Each age's own boss (Ian, 2026-12-05: "Each age should have its own boss") is in
[ages.md](ages.md).

To play a fight in survival with any gear and skills, unable to die, and log how hard it was for balancing, see
[trials.md](trials.md) (`/exile trial`).

MineTorio’s [Queen and Overmind](minetorio-mid-bosses.md) are optional Act 7 and 8 mid-bosses; their trophies are alchemy ingredients (#1529).
Terramity's [Gob and the Trial Guardian](terramity-side-bosses.md) are optional Act 3 and Act 5 side bosses, kept as the mod's fights; their trophies are Tinkers parts (#3264).

## The ladder

Rungs are acts. The pack has eleven acts, 0 to 10 (Act 11 folded into Act 10, #568); rung N is Act N's boss, and Act 0
has none. Act 10 holds everything after rung 9: the four Reach bosses in any order, the Hollow Star in the Dark Realm,
then two post-finale tiers that change no act, *Afterlight* (the optional Echoes and the Archon) and the *Recurrence*
(the boss rush).

In game the ladder is the Wake Hall's Reckoning Board (`mods/exile-frontier/.../wake/`), read from
`data/exile_frontier/exile/boss_ladder/frontier.json`: a new rung boss shows up on it once its entity is registered,
so add its row there (main rungs only; side bosses stay off the board).

Status: **built** = a fight exists in `mods/exile-frontier/.../boss/` (models on `claude/frontier-art-14`, not merged);
**drafted** = an issue carried a draft; **new** = first written in this pass. *Side* = no roster row yet (see questions).

| Rung | Boss | Status | Signature verb | Model | Plan |
| --- | --- | --- | --- | --- | --- |
| 1 | The Tolling Ring | built | Be off the ground on the beat: jump the toll, stay down for the Hush | Bronze bell chandelier, 6 blocks, multipart bells | [01](01-tolling-ring.md) |
| 1b *side* | The Ooze Regent | slice 1 built, uncompiled (#2579) | Go inside: dive into the gel to strike its nucleus, out before it clenches | A sky-blue drop of gel round a living nucleus, crystal-crowned, 4 blocks | [02](02-ooze-regent.md) |
| 2 | The Splinter Matriarch | slice 1 built (#2046; arena #13) | Unstring her: snap web pegs to choose her lanes, snap her strand to drop her | Ink-violet crystal spider, 5 blocks, multipart | [03](03-splinter-matriarch.md) |
| 2 *side* | The Thrummother | slice 1 built, uncompiled (#2580, #2581) | Read her dance: spoke and buzz count say where the swarm lands | Comb-crusted queen bee, 5.4 blocks long | [04](04-thrummother.md) |
| 3 | The Mossback Engine | slice 1 built, uncompiled (#2297, #2578) | Lead its burrow: plough out the cogvines and break it on the piers' footings | Create-cased brass pill bug, 6.1 blocks, that curls into a drill wheel and tunnels | [05](05-mossback-engine.md) |
| 4 | The Foundry Keeper | built | Quench it: lure it white-hot under a sluice | Tall grey cast-iron caster carrying a fireclay crucible, 4.1 blocks | [06](06-foundry-keeper.md) |
| 5 | The Slag Regent | built | Choke its draught: crank the four flue dampers shut | Walking blast furnace, 4.4 blocks | [07](07-slag-regent.md) |
| 5 | The Gale Orrery | built | Find the lee: put something solid between you and the gust | Brass armillary sphere, 6.5 blocks, detachable ring | [08](08-gale-orrery.md) |
| 5 *side* | Anu | new (2026-12-07, from Fossils and Archaeology by Ian's word; #2493) | Tip his scales: pile your blows on his heart's side until the pan grounds and spills his heart | A gaunt seven-block piglin god in tar-black linen and a gold tusked mask, a balance beam across his shoulders, heart and feather in its pans | [27](27-anu.md) |
| 5 *side* | The Mother | new (2026-12-10, from Vampirism, kept and layered; [#3061](https://github.com/cybersicilian/exilecraft/issues/3061)) | Bleed her roots: cut the remains her pulse is drawing through, since a dormant one takes a quarter | Vampirism's buried heart in a root-filled chamber under a vampire forest, her remains knotted through the roots | [31](31-mother.md) |
| 5 *side* | The Keel Widow | new (2026-12-14, the open sea's boss by the calls dashboard, csea-4; [#3508](https://github.com/cybersicilian/exilecraft/issues/3508)) | Strand her: draw her charge over the bank's crest in the trough of the swell, since she is hurt in earnest only aground | A bronze-green manta 14 blocks across with a whip tail, amp eels schooling round her | [32](32-keel-widow.md) |
| 6 | The Warden | new (vanilla rework) | Pass the noise: choose who is loud and who is silent | Vanilla Warden rig at 1.25, bone plates, Echo Heart | [09](09-warden.md) |
| 6 *side* | The Dread Lich | new (2026-12-06, from Ice and Fire by Ian's word; #2536) | Close the lid on him: he re-forms from one of nine graves, and a closed lid leaves him spent | A hunched five-block skeleton in rotted linen, black-iron ribs, a cold-blue flame for a face, a lantern staff | [28](28-dread-lich.md) |
| 6 *side* | The Lich Lord | new (2026-12-17, by Ian's word: lord of the Fortress of Solitude over the Hardlands; the fight is built on stand-in art and not yet played) | Never stand alone: he takes his due only from the lonely, so stay within 5 blocks of a friend, a pet or a freed prisoner | A crowned lich 5 blocks tall in a king's rotted mantle, on a throne he carries with him | [33](33-lich-lord.md) |
| 6 *side* | The Dread Queen | new (2026-12-06, from Ice and Fire by Ian's word; #2537) | Unhorse her standards: four riders carry her colours, and she is Commanding while any flies | A tall pale queen in black with an iron crown on a dread-stone throne, four knights on black horses carrying banners | [29](29-dread-queen.md) |
| 7 | The Wither | new (vanilla rework) | Settle the tithe: clear each player's timed brand by touch, or bank it at a Tithe Post | Three skulls on an obsidian yoke, star in a cage | [10](10-wither.md) |
| 7 *side* | The Hundredcar | built, not compiled (2026-12-09, Ian: a Destroyer-length burrowing worm; [#3078](https://github.com/cybersicilian/exilecraft/issues/3078)) | Cut it short: break its couplings where they bend open, near the amber tail, since a length under 12 cars burns out and a longer one becomes a second train | A boring train of a hundred gunmetal cars, 150 blocks long and 2 thick, led by a six-petal cutter crown; it swims through natural ground | [30](30-hundredcar.md) |
| 8 | The Ender Dragon | new (vanilla rework) | Haul it out of the sky: harpoon and winch it down together | Vanilla dragon plus an enamel Seal harness | [11](11-ender-dragon.md) |
| 9 *side* | The Gleam Consort | drafted (#55) | Cut your friend out: free the swallowed player before it digests them | Violet gel cube under an enamel veil | [12](12-gleam-consort.md) |
| 9 *side* | Vohr Ym Terat | slice 1 built (#2069); placement Ian's (#2068) | Move the light: her reap falls along her shadow, so set the light that throws it off your friends | Six-block white harlequin, a gold mask clasped to a spike through a shadow head, a scythe | [24](24-vohr-ym-terat.md) |
| 9 | The Sapper Leviathan | new (2026-12-03, replaces the Siege Loom by Ian's card) | Make it overreach: its ring-plates part only at full stretch, so draw its strike to the end of its reach | An armoured living worm, bronze rings over oxblood flesh, chained in its stall, 48 blocks | [13](13-sapper-leviathan.md) |
| 9 | The Crane Foreman | new (2026-12-03, replaces the Cannon Walker) | Knot its booms: each head hunts whoever it chalked, so swap sides and make two strikes cross | A blued-black crane on four outriggers, five arms each a tool in its own enamel, one amber lamp, 12 blocks | [14](14-crane-foreman.md) |
| 9 | The Iron Harrier | new (2026-12-03, replaces the Drill Abbot) | Make it stall: get a quarry above its stall line and it climbs until its wings lose the air | A barn-sized iron ornithopter on four sail-wings, 16 of wingspan | [15](15-iron-harrier.md) |
| 9 *age* | The Selenarch | new (2026-12-05, Act 9's own boss by Ian's card; [#2290](https://github.com/cybersicilian/exilecraft/issues/2290)) | Drive it over the edge: push it while it is light (airborne or skidding) off the Shelf's Lip, and each fall breaks a plate | A colossal lunar ram, anorthosite plates and ringed impact-glass horns, 9 blocks at the shoulder | [26](26-selenarch.md) |
| 9 *side* | The Concord Engine | re-planned for the new trio (2026-12-13, #2074); not built, and the model in the mod is still the old three's | Uncouple it: spring each coupling by its own engine's verb (stall the Harrier, knot the booms, make the worm overreach) | The Leviathan carrying the Foreman on its collar and the Harrier on the crane's mast, about 14 blocks | [25](25-concord-engine.md) |
| 10 Reach | The Escapement | new | Walk the stopped moment: move to safety while time is locked | Walking longcase clock, 9.9 blocks | [16](16-escapement.md) |
| 10 Reach | The Crucible Wyrm | new | Ride it: board at a breach, break beads, get off before the dive | 44-block serpent of kiln-glass beads | [17](17-crucible-wyrm.md) |
| 10 Reach | The Arc Tyrant | new | Earth its landing: throw the target spire's breaker before the stroke | Crowned coil-chested conductor, 7.5 blocks | [18](18-arc-tyrant.md) |
| 10 Reach | The Prism Choir | new | Return the song: turn mirrors home so each beam cracks its bell | The Tolling Ring turned over, in crystal | [19](19-prism-choir.md) |
| 10 | The Hollow Star | new | Carry the stars home against its pull while the group covers | 24-block Nullium cube, star of rays, 40 blocks | [20](20-hollow-star.md) |
| 10 Core | Kaplan, Lieutenant of Einhar | arena built; fight slice 1 (floor, stride, lines, Fall, Climb, Felling Stroke) #1942; look #2067 | Drop the floor under him: cut out the keys of the bays under his feet (one brings him low, both drop him), and lose that floor | Hooded giant collier, a smoking charcoal clamp on his back, a bearded felling axe; 38 blocks (as his colossi), axe, hand and clamp attacking at once | [23](23-kaplan.md) |
| 10 Afterlight | The Echoes (three) | new (#182) | Fall: live 3 s ahead. Chord: stand together or apart on call. Voice: strike the first voice | Caged star / cracked cube with notes / robed light figure | [21](21-echoes.md) |
| 10 Afterlight | The Archon | new (#182) | Choose where you'll be put back on his Count | Thin artificer wearing the twelfth pod's shell | [22](22-archon.md) |
| 10 Recurrence | The Recurrence | built (rush) | Every boss in ladder order | None (boss rush) | none |

### Boss health: one convention (2026-12-06, #2254)

**Every boss plan states its health as the solo base**: one player in the fight, before Exile Core's monster-level
multiplier. Code scales it for the group by `Scaling.partyHealthFactor`, 1 + 0.75(n - 1), counting players within 48
blocks (`AttackDirector`, `PartyScaling.scale`): x1 solo, x1.75 for two, x3.25 for four, x6.25 for eight, never lowered
mid-fight. A plan may add the four-player figure in brackets as a read-out, always as the solo base x3.25, and says so
(for example Ring "1000 solo, 3250 four"). A plan that quotes only a four-player number is wrong until it is divided
by 3.25. Ian has not ruled, so this is the default that matches the code and most plans; the call is recorded in
[DESIGN-CALLS](../progression/DESIGN-CALLS.md) (Boss health convention).

Data that follows the roster (what exists as of 2026-12-06; the rest waits on its entity or core item being built, since
a tag or share naming an unregistered entity or item would fail to load):

| Data | Lists now | Waits on |
| --- | --- | --- |
| `exile/boss_ladder/frontier.json` (Reckoning Board) | every ladder boss through Act 10, with the Act 9 trio as Sapper Leviathan, Crane Foreman, Iron Harrier (#2080) | nothing; unregistered rungs stay off the board |
| `#exile_core:boss_fights` | Ring, Keeper, Regent, Orrery, Matriarch, Vohr, Kaplan (wipe resets him, `boss_fights_reset`, #2078), the Selenarch (#3094: a wipe despawns it, its `remove` puts the Shelf back, and a new Air Lure calls it again) | Wither and Dragon (kept out, DESIGN-CALLS #2078); the trio and the rest as built |
| `exile/boss_shares/` | Matriarch, Ring, Keeper, Regent, Orrery, Selenarch (Frontier); Slider, Sun Spirit, Valkyrie Queen (Aether pack) | Mossback, Vohr, Kaplan and the trio (cores renamed `leviathan_core`, `foreman_core`, `harrier_core`, unbuilt) |

## Cross-boss review

### Collisions and breaks (all fifteen fixes are applied in the plans; this is the record)

| Plan to change | What collides or breaks | Fix |
| --- | --- | --- |
| [15 Drill Abbot](15-drill-abbot.md) | **Verb.** Bore Charge into a carbide rib is the Mossback's lead burrow into a pier: a dust lane, a crash into an arena pillar, x2 on a weak point. Its Hollow counter (camp a rib 100 ticks) is the Walker's (hold cover 100 ticks), same rung. | New verb. Recommended: **dig in.** The spoil deck is the one floor on the ladder the group may dig. Trenches, dug or cut by Undercut, are cover from Censer Sweep and Spoil Throw. The gearbox opens when an Undercut plume breaks into a player-dug trench and stalls. Bore Charge stays as a plain dodge. Keep the Descent. Give it a new Hollow counter (e.g. "dig the same trench twice and it fills it"). |
| [17 Crucible Wyrm](17-crucible-wyrm.md) | **Verb.** "Hook and haul, ease off when it thrashes, full damage only once landed" is the Dragon's: harpoon, winch, "let go of the crank when it roars", x0.3 aloft. The Annealer (its citadel mid-boss) works four cranked flue dampers, which is the Slag Regent's verb. The header says rung 10, which is the Hollow Star's. | New verb. Recommended: **ride it.** Board at a breach, run the beads breaking them while it swims, and get off before the 15-tick dive tell. The Great Haul becomes a last ride into the sea gate. The tether (HaulLine) stays the Dragon's. Give the Annealer a verb that uses neither dampers nor water. Header: "Reach boss, between rungs 9 and 10". |
| [19 Prism Choir](19-prism-choir.md) | **Attack.** Glass Toll (hits anyone off the ground, stay down) is the Ring's Hush, now in the Ring's plan. The P2 Bronze/Glass alternation replays the Ring's Toll/Hush bar, and the P3 toll pair replays its Dissonant echo. | Keep the bronze toll only as the rhyme: the P2 opening, the echo bells and the Octave's last note. Cut the Glass Toll, the alternation and the toll pair. The verb takes over the anti-wings job: a Solo aimed at anyone more than 3 blocks up, returned like any Solo. Fill the P3 slot with a beam attack. |
| [08 Gale Orrery](08-gale-orrery.md) | **Attack.** Ring sweep (the ring stands on edge, a 3-block spark lane, it rolls) has the same tell and answer as the Ring's Wheel (2-block spark lane, rolls), and both echo the Mossback's signature roll. | Cut Ring sweep, or make it a wind attack answered by the lee (the ring spins flat and throws a gust jet along the vane bearing that only cover stops). P1 and P2 still have 3 to 4 attacks each. |
| [01 Tolling Ring](01-tolling-ring.md) | **Attack.** The Wheel (a ring rolling a marked lane) shows the Mossback's signature roll two rungs early. It also pauses the Ring's own verb, since tolls stop while it is on its edge. | Cut The Wheel. After the Falter, run the loose-bell and Hourstrike phrase. If the Ring survives the Last Hour, it goes back to the toll/Hush bar with its shield off. |
| [04 Thrummother](04-thrummother.md) | **Attack.** Charge (3-wide dust lane to the wall, stuck 40 ticks at x1.5, breaks pillars) is the Mossback's verb one act early. | Keep the Charge as a lane dodge with no stuck window and no pillar break. Her damage windows come from reading the dance. |
| [10 Wither](10-wither.md) | **Verb, near.** Side heads fire only at brand holders, so the brand works as the boss's attention token. "Pass the tithe" then plays as the Warden's "pass the noise" one rung later: both hand the boss's focus around the group. | Give the side heads their own targeting (nearest, farthest, crowding). The brand becomes only a timed debt, passed by contact or banked at posts, and the verb line stops reading "pass the ...". |
| [21 Echoes](21-echoes.md) | **Hollow.** The Remembered Fall's counter ("dodge the same way twice and it lands where you will go") is the Thrummother's, word for word. **Curve.** Two phases each makes the post-finale tier thinner than the 3-phase Reach bosses before it. | Give it a counter tied to its verb (e.g. "wait out the ghost in the same safe band twice and the real strike widens into it, shown by the ghost"). Use 3 phases per Echo, about 5 to 6 minutes, with Dissonant changing the third. |
| [22 Archon](22-archon.md) | **Roster.** The summon requires the three Echo Cores, but the roster and the Echoes plan open the twelfth pod when the Hollow Star falls. **Curve.** Level 95 is below the Echoes and the Hollow Star (both 100). | Write the roster's gate into Summon and keep Echo-core gating as Q1 only. Set the level to 100 (band 95 to 100). |
| [18 Arc Tyrant](18-arc-tyrant.md) | **Set piece.** The Grand Earthing ends with the throne spire toppling along a shadow lane into a wall that reroutes the arena. That is the Dragon's Sky Breaks (pillars fall along drawn lanes into ridges), and it comes just before the Hollow Star's falling face. | Keep the latch run, the six-spire earthing and the 48-block fall. Drop the topple: the throne stands, and its crown and the six spires go dark for the x2 window. |
| [09 Warden](09-warden.md) | **Names.** "The Hush" is also the Ring's attack, with a different answer (Ring: stay grounded; Warden: stay still). "Echo Marks" and "Echo Step" collide with the Echoes in Afterlight. | Rename them, e.g. the Listen, Sound Marks, Sound Step. Echo Heart stays, because the roster names it. |
| [12 Gleam Consort](12-gleam-consort.md) | **Names, stale question.** "Starfall dive" is the Echoes' Starfall Dive, and the Echo is literally a star. Q3 assumes the Ooze Regent does not engulf. Its plan does go inside, but voluntarily and with no hold, so the two stand together. | Rename the dive (e.g. Plunge). Rewrite Q3, or drop it. |
| [06 Foundry Keeper](06-foundry-keeper.md) (Ian, 2026-12-03: "a bit more distinct from the Slag Regent") | **Look and attacks.** Both were hunched blackened-iron furnaces with a glowing chest door, a chimney and cobalt bands. Tong Slam was the Maul Slam (a mark ahead, step aside), the Blowout a disc you ran out of like the Backdraft, the Great Casting's moat the Tapping's run, and the Dissonant Leaking Trail the Slag Trail. | The Regent is the fire, the Keeper the hand. The Keeper becomes a tall, upright grey cast-iron caster with copper fittings, carrying a fireclay crucible, its whole iron skin glowing with heat. Tong Clap (an arc you hug inside) replaces the slam; the Blowout jets along six lines you stand between; the moat and the Leaking Trail are cut. Verb, sluices and the Great Casting stay. |
| [14 Cannon Walker](14-cannon-walker.md) | **Moot question.** Q3 (Erg or Barrens) is already settled by `docs/inspiration/2026-11-29-acts-5-onward.md`: Loom under the Stonewood Barrens, Walker at the Erg's edge, Abbot under the Tusk Steppe. | Drop Q3. |
| [17 Crucible Wyrm](17-crucible-wyrm.md) (2026-12-03) | **Name.** Its epithet *Incandescent Leviathan* collides with the Sapper Leviathan, Act 9's worm. | The Wyrm's epithet becomes *Incandescent Serpent* ([epithets.md](epithets.md)); the worm Ian asked for keeps the word. |

### Checked and left alone

- **The Selenarch (drive it over the edge)**, 2026-12-05, Act 9's own boss on the Moon. It is the only push or
  ring-out verb on the ladder. Kaplan falls because his floor is cut, not pushed, and the Iron Harrier falls by its own
  climb. It works no arena device (the five stay five). Its Dissonant phase is *Zenith*, since the Orrery's finisher is
  *Apogee*.
- **Ooze Regent (go inside) and Gleam Consort (cut your friend out).** Both put a player inside the gel. The Regent's
  dive is voluntary and ends in an expel; the Consort's is a forced hold that the group must break. The verbs are
  distinct.
- **The new Act 9 trio** (2026-12-03, Ian: the old three "feel shit"; by his cards a new trio from scratch, the
  worm in the Loom's place, an armoured living worm). Checked against the ladder: the **Sapper Leviathan** (make it
  overreach) is not the Mossback's lead burrow (that steers a dig into a pier; this baits a strike to the end of a
  chain or an arc), nor the Crucible Wyrm's ride, nor the Void Worm (Alex's Mobs, the End), and it swallows no one
  (Ooze, Consort). Its *Last Heresy* answers the Mossback's *First Heresy* on purpose. The **Crane Foreman** (knot
  its booms) is the only verb about crossing two of a boss's own blows; Kaplan's many limbs strike at once but are
  answered by his floor. The **Iron Harrier** (make it stall) brings a flyer down, as the Dragon's winch does, but
  the lesson differs: the Dragon is hauled down by the group's hands on a rope, the Harrier falls by its own flight
  when baited past a ceiling. None of the three works an arena device. Their finishers (Taken Under,
  Clamshelled, Stooped On) are not swallows and not the Dragon's Carried Off.
- **Ring and Slag Regent slag wave.** Both plans already agree to cut the built slag wave. Answer it once (questions).
- **Escapement's Striking Hour at 15%** echoes the Ring's Last Hour (twelve strokes). Its answer is wedge positioning
  inside a lock, not jumping, so it can stay; consider a different threshold.
- **Ladder texture.** Six bosses ask the group to work an arena device: Keeper sluices, Regent dampers, Dragon winches,
  Tyrant breakers, Choir mirrors and Loom cards (the cards left with the Loom on 2026-12-03, so five remain). Each
  verb is distinct, but a seventh would be one too many. The Reach mid-bosses also work devices (the Escapement
  Governor's brakes, the Arc Tyrant Capacitor's insulation, the Occultor's mirrors and shadow pins). They are short
  gate fights that rehearse their capstone's own device, so they count with that capstone, not as a seventh (#1168).
  The Occultor's verb was changed on 2026-12-09 from "keep it lit" to "pin its shadow" (set a beam's path ahead of it),
  so it no longer shares the Hand of the Meridian's held light. Second
  Starfall star visuals recur at the Ring (cosmetic), the Dragon and the Consort; that is the story of Act 9 and fine.
- **Kaplan (drop the floor under him) against the Drill Abbot, the Keeper and the arena devices** (2026-12-03). The
  Abbot's floor is dug for cover and nothing falls. The Keeper is lured under a sluice the arena works. Kaplan's keys
  are weak points any lens can break, with no held use, so he is not a seventh arena device. His verb spends the
  group's own floor, which no other boss does. Redrawn the same day as a 38-block giant in four phases (Ian: "massive
  and challenge many things at once"), and checked again: his **Grab** is not the Gleam Consort's swallow (it ends on
  its own in 60 ticks with a throw, the held player fights on at his mask, and freeing them is a shortcut, not the
  lesson); **the trespasser** is a place, not a token passed round as the Warden's noise is, and it only serves his
  verb (it walks him over a cut bay); **the Summons** breaks first to his verb, so it is not the First Voice's
  strike-before-it-speaks.
- **Fairness.** Every plan gives tells with tick counts, a grace window after knockdown, a largest single hit at or
  under 50%, and a stated way out of the hardest combination. Nothing scanned reads as off-screen or random.
- **Length.** Most plans run 350 to 480 lines against the brief's 200 to 350. Trim when revising.

## Shared boss primitives

Build these once in Exile Frontier (`boss/` and subpackages). "Grows from" names the built code each one replaces.

| Primitive | What it does | Used by | Grows from |
| --- | --- | --- | --- |
| **FrontierBoss** base | Synced PHASE and STATE, boss bar, thresholds including the Dissonant extra phase, invulnerable scripted transitions, world flag, `Resonance.bossFell`, per-participant loot | All 22 | The PHASE accessor and `ServerBossEvent` copied into `TollingRingEntity`, `FoundryKeeperEntity`, `SlagRegentEntity`, `GaleOrreryEntity`. First slice landed (#560): `boss/FrontierBoss` holds the phase, bar, persistence and Hollow seal for all four |
| **BossArena** | Centre and shape, leash with walk-home-and-heal (only to the phase top), reset on wipe or empty, Hollow seal, placed-block policy (crumble, slump, melt), anti-pillar and anti-dig answers, outside-damage refusal, fall catch | All 22 | `LEASH` in the Keeper and Regent, the Regent's anti-pillar `Eruption`, `Recurrence` arena stamping, `ArenaSeal` (Hollow's seal, #183). First slice landed (#891): `boss/BossArena` holds the centre and leash (walk home, heal 1% a second) for the Keeper and the Regent |
| **Telegraph + GroundMarks** | Scheduled tell then impact: tell ticks, entity event, sound, and a synced floor shape (circle, ring, lane/strip, cone, line, cross, footprint, wedge, flood fill), with a fill-mark countdown | All 22 | The Regent's `Wave`, the Orrery's `Strike`, the Ring's toll tell. First slice landed (2026-12-03): `FrontierBoss.windup(ticks, GroundMark, land)` and `boss/GroundMark`, a circle with a fill-mark countdown in server particles, on the Regent's slam |
| **AttackDirector** (fairness) | Data rules: tells in flight (cap 2), minimum landing spacing per player, per-player grace after a big hit or knockdown (`BossHitGrace`), a way-out check (`SafeCell`), damage as a share of on-band health, group scaling ×(1 + 0.75(n − 1)) with count tables | All 22 (merges AttackScheduler, AttackClock, BossSequencer, TelegraphScheduler, AttackBudget, SafeCell/WayOut, BossScaling) | New; the per-boss timers in the built four. First slice landed (#892): `boss/AttackDirector` in FrontierBoss holds the tell cap, landing spacing, per-player grace and group scaling; the Orrery's gusts and strikes and the Regent's waves ask it. Left: the way-out check and damage as a share of band health |
| **BossCombo** (strings) | A boss's moves chained into strings that branch on the dodge: a graph of links (after, a read of the partner, next, gap, weight), read on each blow's beat; each link a whole move with its own tell, admitted by the AttackDirector; no partner struck twice in a string; optionally danced to a count (every blow after the first lands on it); the boss may travel to the next move's mark in each gap; it hears whether the string ran clean (Ian, 2026-12-03: "detailed, dynamic, combos", "a lethal ballerina") | Any boss with melee strings (Vohr first; Kaplan, the Keeper, the Warden fit) | Landed (2026-12-03): `boss/BossCombo`, `BossComboGameTest`; Vohr's choreography in `boss/vohr/VohrCombos` |
| **BossParts + PoseTrack** | Multipart hitboxes placed from one common-side pose track that also drives the client's animation, with per-part multipliers, health and clang parts | Regent (first), Ring, Ooze, Matriarch, Thrummother, Mossback, Keeper (tongs), Orrery (bob), Wither, Dragon (resized vanilla parts), Leviathan (plates and seams), Foreman (hoses and heads), Harrier (sails), Escapement, Wyrm, Choir, Hollow Star, Echoes | Built on Monster Expansion's parts (Ian, 2026-12-03, #890): `boss/parts` (`PartedBoss`, `BossParts` zones and wear, `BossPartEntity` = its `MonsterPartEntity`), posed by its server `AnimationPlayer` from the boss's GeckoLib files (`BedrockRig`) |
| **FightBlocks** | Boss-placed temporary blocks with owner, expiry and NBT save; restore on death, reset or unload; `ArenaStage` scheduled removals and swaps; template snapshot and restore; pose-to-blocks hand-off | Ooze, Thrummother, Mossback, Keeper, Regent, Warden, Wither, Dragon (pillars), Consort, Loom, Walker, Abbot, Wyrm, Tyrant, Choir, Hollow Star, Kaplan | First slice landed (2026-12-03, #1942): `boss/FightBlocks`, a box noted, cleared and restored block for block and saved as a palette (Kaplan's bays). Left: placed temporary blocks with owner and expiry, `ArenaStage`, pose-to-blocks; the Regent's saved `fires` map |
| **BossWreck** | What a boss does to the standing ground: craters, breaches, wading, a field that turns the ground; every change noted with what stood first, mended in full on a wipe and only in the arena's built stone on a kill; grades by hardness, never block entities, levers or `#boss_proof`; obeys mob griefing ([wreck-and-passives.md](wreck-and-passives.md)) | Heavy and light bosses on the roster in that file | Landed 2026-12-07: `boss/BossWreck`, `BossWreckGameTest`; the Regent's slam, leap and bonk (`RegentWreck`) |
| **Passives** | What a boss does on its own every tick it stands, with no blow: `Wake` (footfalls), `Trample` (wades through), `Scorch` (a field), `Tend` (its round at rest), narrowed by stance or phase; always shown, never hidden damage (Ian, 2026-12-07: "bosses should have passive behavior as well") | All 22, rows in [wreck-and-passives.md](wreck-and-passives.md) | Landed 2026-12-07: `boss/passive/`, run by `FrontierBoss.passiveList()`; the Regent's four first; Kaplan's Ember Wake is a `Wake` |
| **ArenaControl** | A player-worked arena device: held-use progress (group-scaled, paused by damage), throw, latch and spring-back, a state the boss can read and undo, and Create drive input | Keeper (sluices), Regent (dampers), Dragon (winches), Tyrant (breakers), Choir (mirrors); Loom cards stay local | New |
| **Linked adds and weak points** | Owned adds keyed by UUID that shield the boss (takes 1/5 while they live), breakable linked entities with crack stages, orbiting parts | Ring (bells), Orrery (planets), Matriarch (pegs), Choir (bells), Echoes (Chord notes) | `TollingBellEntity`, `OrreryPlanetEntity.setOrbit` |
| **HollowCounter + DwellTracker** | One per-boss Hollow hook instead of scattered `Resonance.hollow` checks, plus per-player habit tracking (still, above, in cover, near X, dodge side, path) | All 22 | The Regent's `aboveTicks`, the Orrery's `stillFor`, the Keeper's `learn()` |
| **ArenaScene** | A scripted set-piece step list: boss untargetable, attacks paused, its own tells allowed, and the outcome picks the next phase | Ooze (Drink), Matriarch, Thrummother, Mossback, Keeper, Regent, Warden (Stalk), Wither, Dragon, Consort (Veil), Leviathan (the anchor), Foreman (Standing Order), Harrier (the iris), Echoes, Archon | New; part of FrontierBoss's transitions |
| **Hold** | A capped hold with break-out, ally free and a grace window | Mossback (vines), Consort (swallow) | Exile Core's rooted effect |
| **ForceField + cover ray** | Directional or radial push with crouch, lee and per-entity factors, plus a block ray that tests cover from a source | Orrery (wind), Hollow Star (Draw), Thrummother (Fan), Choir (pane shelter) | The Orrery's built gusts |
| **FallingStar** | A star projectile with a landing circle, flight time fixed at launch, and a crater | Dragon, Consort, Hollow Star, Echoes, Archon, Starfall craters | New: one name, `FallingStarEntity` (the Dragon plan first called it `StarShardEntity`; #2065) |
| **BossShot** | A boss's own projectile (Ian, 2026-12-03: "every boss that fires projectiles needs its own projectiles"): a model of its own from the boss's palette, turned along its flight, a looping `flight` clip, more than one look by `look_<n>` bones | Every boss that throws something (a FallingStar is one too) | Landed 2026-12-03 (#2065): `boss/BossShot`, `client/BossShotRenderer`, `tools/textures/shot_rig.py`; the Regent's `molten_glob` and `flue_jet`, the Matriarch's `matriarch_glob` and `matriarch_shard` |
| **Model kit** | GlowLayer, `Keys` event numbers from 70, a shown-part mask, ring-segment builder | Ring, Orrery, Choir, Escapement, Tyrant, Archon, all models | `TollingRingModel` (`bellShown`, hoop) and `Keys.java` on the art branch |

Keep these in their boss until a second consumer arrives: NoiseField (Warden), PassableMark (Wither), Tether
(Dragon, once the Wyrm drops its haul), TimeLock (Escapement), CircuitSwitch latch pairs (Tyrant), LightBeam and
Reflector (Choir; the Prism Reach doors are the second), SegmentChain (Wyrm), Carryable (Hollow Star), DelayedReplay
(Echoes; the Archon may share), PlayerPattern (Archon, in Exile Core), RailGraph/PerchGraph (Matriarch and Tyrant:
merge when the second is built), SplitPool (Matriarch), Toll (Ring, plus the Choir's bronze rhyme).

## Building a boss's look (GeckoLib, 2026-12-03)

The Slag Regent and the Gale Orrery are the first two bosses on this pipeline; the rest follow it as they are built.
Ian's bar: "animated, high fidelity, dynamic, and imposing", every blow with a wind-up, weight and follow-through you
can read, and still Minecraftesque (box models, pixel art from palette ramps, two texels a model pixel).

1. **Concept and draft.** A concept sheet and a brief go to ChatGPT, which drafts the model as a Bedrock
   `.geo.json` plus a first animation file. Both live in `tools/textures/boss_drafts/` with the prompt they came from
   (`<boss>_model_prompt.txt`).
2. **Rig script** (optional, `boss_drafts/<boss>_rig.py`): rebuilds parts the draft stepped badly, in place, with
   `tools/textures/geo_build.py` (rings, arcs and rods out of rotated cubes, sizes on the 0.5-pixel grid). The Orrery's
   gale ring, gimbal, arms, moon and weathervane come from `gale_orrery_rig.py`. A model built from scratch uses
   `geo_rig.py`, the kit the Act 9 engines are rigged with: bones, two-bone limbs (`two_bone`: the Walker's legs plant
   their feet, the Abbot's arm keeps its hand on its drill), clips sampled from a pose function (`sampled`), and
   `point` / `extent` to check where a part lands. `subtree`, `graft` and `renamed` compose one boss from others' rigs:
   the Concord Engine is the Walker, the Abbot and the Loom grafted under prefixes, so their skins and every clip
   written for them play on the copies. A body that follows its head along a path (a worm, a serpent, a chain) uses
   `geo_spine.py`: a `Turtle` draws the path from legs of length and turn, and a `Chain` of joints set along it (rest
   along +z) is posed so each joint sits on the path at its spacing behind the head, as joint rotations GeckoLib can
   play; `layer` adds poses (a stretch, a swell, a jaw) over it. The Sapper Leviathan's rear, sweep, breach and coil
   are built this way (#2079).
3. **Materials** (`<boss>.materials.json`): each bone's palette ramp and finishes (verdigris, filigree, ticks, rivets,
   rust, glow), painted by `geo_paint.py` / `skin.py` into a 2× HD skin and its `_glowmask`. The Act 9 engines brought
   `enamel`, `chrome`, `void_violet` and `engine_bronze`, and `chipped` / `primer` (enamel flaked to engine bronze or
   grey at the edges); polished chrome and enamel mottle less (`skin.py`'s `CALM`) and chrome carries a brighter band.
   A bone whose entry says `"same": "<other bone>"` wears that bone's skin cube for cube (their cubes' sizes must
   match) and takes no room on the sheet: mirrored wings, a worm's repeated rings and a crane's four booms each cost
   one patch, which is how the Leviathan's 531 cubes fit one 2048² sheet.
   **Painted as one body** (Ian, 2026-12-16: "all the models need better skins"): `skin_form.py` stands the whole model
   at rest and gives each face what a painter would see there, so a body never reads as a stack of crates. A material's
   swatch runs on from box to box, creases and undersides fall dark, light falls from above and ahead, wear lies in
   patches across the body, and an edge is lit only where it is a real corner (no line where two boxes are flush, a
   crease where parts meet). Glass and gel keep `skin.py`'s painters; the critters (`creatures.py`) still paint box by
   box (`form=False`). Finishes of its own: `wrapped` (linen bands), `soaked` (a dark wet hem), `hem` and `gilt` (braid
   along the cloth's outline in the `trim` metal), `harlequin`; a look's `tone` shifts it lighter or darker.
   **Colour blocks:** `boss_drafts/looks.json` lays a second look over named bones of a model, so no boss is one
   material from head to foot. Judge a skin whole first: at thumbnail size its parts should read by colour alone.
   When the patches no longer fit on shelves, `geo_paint.py`'s `pack_tight` nests them into each other's empty
   corners instead (only then, so other layouts stay as they are): Kaplan at 38 blocks fits one 2048² sheet this way.
   A band round a big box is four strips, not a ring: a ring as one box spends a whole top face on the sheet.
4. **Choreography** (`<model>.choreo.json`, or a script that writes it such as `gale_orrery_choreo.py`): key poses
   with easing, springs for what trails, hangs for what dangles, beats for a summon cut to its theme. `anim.py` bakes
   them at 20 fps into GeckoLib clips that replace the draft's of the same name. A clip that stays on the ground
   (a summon's kneel and rise, a slump, a stamp) sets `"ground": true`: every frame, the root comes down or up until
   the posed model's lowest corner sits where its rest pose's does, so the pose meets the floor however its joints
   are keyed (a boss whose legs hang from `root` sinks nothing by lowering `body`; the Keeper's seated slump hung a
   block up until it was grounded). `"ground": {"on": ["left_leg", "right_leg"]}` keeps the floor to the parts that
   bear the weight, so a maul swung low grazes the ground instead of lifting the feet off it. Grounding moves the whole
   model, so each key pose must still put its weight-bearing parts level: a toe keyed down into the floor leaves the
   other foot hanging (the Regent's feet, #2066). `anim.py --ground CLIPS MODEL` lists every clip's lowest point
   against the rest pose's, so a clip that floats or sinks shows before the game. A hang is a pendulum under gravity
   carried by its parent's real motion, with a loose grip, a floor it comes to rest on and a cone it stays in (the
   Regent's ladle); springs driven by a hanging bone see its swing (the slag sloshes). A clip's `"tracks"` give bones
   keys of their own on cycles (`period`, `offset`), for a loop that runs on its own controller over everything else
   (the Regent's `slag`: bubbles swell and pop, drips stretch and fall); keys may scale as well as turn and move. **Effects** (Ian, 2026-12-03: "make sure attacks
   have particle effects, etc. as well") go beside it in `<model>.effects.json`, on the clip's clock: particles at a
   bone (any `/particle` argument, with a count, scatter, drift, a ground ring thrown out or drawn in) and sounds,
   which `anim_fx.py` bakes into the clips' GeckoLib `particle_effects` and `sound_effects`. Named `points` (the
   Regent's five flue mouths, its maul head) keep the file short. Every attack clip gets its motion's effects: what
   the wind-up throws off, the swing's trail, the landing. What a blow does where it lands stays on the server.
   Every boss fight gets them (Ian: "For all boss fights as well, you'll need to choreograph effects, etc."): the
   Regent, the Tolling Ring and its bells, the Gale Orrery and its planets have theirs; later bosses as their models
   land (#1992). Read the entity's own `playSound`/`sendParticles` first so nothing doubles, and throw from a closed
   part's surface (`ring`) or an opening, since the part hides what is inside it.
   **Bespoke particles** (Ian, 2026-12-03: "particle effects should be bespoke for bosses too"): a boss throws its
   own particles, in its clips and from the server alike, never vanilla's stand-ins; vanilla's stay only for the
   world's own matter (the ground it digs, the rain). Its set is `assets/exile_frontier/boss_particles/<boss>.json`
   (each particle's frames, pick by age, at random or flickering, life, size, `scale`/`alpha`/`tint` stops over its
   life, gravity, friction, jitter, a `pop` at birth for what spits, spin, glow, collide, `flat` on the ground, `far`;
   the `models` that throw it; the vanilla particle each `replaces`), its sprites are pixeled by hand in
   `boss_drafts/<boss>.particles.txt` from `palette.json` ramps, 8 px a frame as vanilla's are, 16 for a big one such
   as a blast (too small for a ChatGPT draft to survive the fit), and `tools/textures/boss_particles.py draw` writes
   them. Each is `exile_frontier:<boss>/<name>`: the effects file names
   it like any particle, a server sends it with `BossParticles.of("<boss>").get("<name>")`, and `boss/fx/BossParticles`
   registers every set at startup, so a new one needs no Java. `boss_particles.py swap <boss>` turns the set's models'
   stand-ins into its own (effects file and baked clips, no re-bake), `check` lists every model still on vanilla's,
   and `preview OUT.png` draws the sheets; the geo viewer plays them in their sprites' colour. The Gale Orrery, the
   Tolling Ring, the Slag Regent, the Splinter Matriarch, the Foundry Keeper, the Mossback Engine, the Ooze Regent and
   the Act 9 trio (the Sapper Leviathan, the Crane Foreman, the Iron Harrier) have theirs, and since 2026-12-10 every model with an effects file does (#2061): the Siege Loom, the Cannon Walker and the Drill Abbot (with its Lay-brothers) took theirs last, and the Concord Engine keeps only what the coupling adds (arc, pulse, vent, pall), its three engines' parts throwing their own engine's set. The loose storm's rain is the Orrery's own (splash, drip). `check` also reads the baked clips, since a bake from an older effects file brings vanilla's
   back.
   **Hands and feet** (Ian, 2026-12-16: "refine and improve all the boss models, especially those with hand and toe
   joints"): a hand is jointed fingers and a thumb, never a block. `glove.py` gives a boss of man's height a whole one
   in place of its hand bone's cubes (the Dread Queen, the Archon); `geo_hands.split` adds a joint to a finger already
   drawn (the Dread Lich, Anu, the Arc Tyrant's prongs); Kaplan's are his own (`kaplan_limbs.py`). What each hand does
   in each clip (rest, grip, fist, claw, splay, cup, point) and what it holds is a `Spec` in `boss_hands.py`, and a
   fist is turned onto its haft every frame. A foot's toes, or a boot's toe cap, take a line in `geo_toes.TOES`: they
   are hinged when the model is painted and turned from what the foot does in the baked clip (flat on the floor as the
   heel lifts, hanging when the foot is in the air), so no clip keys them. `bosses.py --only <boss> --skins` writes
   the model, skins and toes again and keeps the shipped clips. A
   weapon held in the fists is carried clear of the body first (`geo_clear.py`, from the rig): the haft shifts a little
   and the arms turn round it, fists kept on it, so a swing never runs a forearm through a hood. The self-collision pass clears five clips at once
   (`EXILE_UNCLIP_JOBS`).
   **Own projectiles** (Ian, 2026-12-03: "every boss that fires projectiles needs its own projectiles"): whatever a
   boss throws flies as its own body, a model painted from the boss's palette, never a vanilla projectile (arrow,
   fireball, wither skull, shulker bullet, wind charge, snowball), a vanilla item drawn flying (magma cream, slime
   ball, amethyst shard) or another boss's projectile. It is a `boss/BossShot`, drawn by `client/BossShotRenderer`
   (one registration line): the model is named for its entity type and modelled round the origin about as big as its
   hitbox, its front (-z) toward where it flies and what trails it toward +z. It loops one `flight` clip (a crust
   that rolls, a drop that quivers, a splinter that spins), and a shot with more than one look keeps each under a
   bone `look_<n>`, picked by the entity's `look()`. `boss_drafts/<model>_rig.py` drafts it with `shot_rig.py`
   (geo, its bones' materials over the boss's, its `flight` choreography), `bosses.py`'s `SHOTS` lists it under its
   boss, and `bosses.py --only <boss> --model <model>` writes it alone on a sheet from 32 px square. Its trail and
   splash are the boss's own particles as above. A boss may fly one shot for several attacks (the Matriarch's
   shard rains). The Slag Regent's glob and its organ's jets of fire, and the Splinter Matriarch's venom, web and shards, have theirs; the
   Foundry Keeper's cast copy is the copied item in the round, glowing hot and tumbling (`CastCopyRenderer`); the
   rest follow as each boss is built (#2065). Their looks are named so no plan falls back on a vanilla shot or another
   boss's: the Ooze Regent `gel_glob` (built); the Regent's Flue Barrage `flue_jet` (built); Vohr's `vohr_spike`
   (built); the Gale Orrery's bearing drop `orrery_bearing` (a brass ball bearing, oil-dark, a ring of rain round it);
   the Crucible Wyrm `wyrm_glass_glob`; the Hollow Star `reef_glob`; the Wither `ash_skull` and `soul_skull`; the
   Dragon `breath_bolt`; the Prism Choir `choir_facet` (a cut facet in its voice's colour, one `look_<n>` a voice);
   the Echoes `echo_shell_shard` and `echo_chime_rod`; Kaplan's `kaplan_coal` (a charcoal billet, one end alight);
   the Consort `consort_shard`, the Escapement `escapement_tooth` and the Arc Tyrant `tyrant_mote`; the Aether
   Keepers' `gust_bolt`, `bog_arrow` and `sun_ember`; the Act 9 trio's in #2101. A falling star is one primitive,
   `FallingStarEntity`.
5. **Check** with `geo_preview.py` (the game's view in a mirror; `--anim`, `--at`, `--frames` for a strip of a clip),
   then **write** everything into the mod with `python3 tools/textures/bosses.py` (it caps every sheet at 1024 a side,
   `sheet_cap.py`, and drops baked keyframes a straight line already gives, `anim_thin.py`: Ian, 2026-12-11, #2725),
   and **play** the clips in
   `tools/textures/geo_viewer/` (the `geo-viewer` server in `.claude/launch.json`, then
   `/tools/textures/geo_viewer/?model=slag_regent`): the game's own files, in the game's view, each move laid over
   the idle as the controllers lay it (and ambient loops such as the slag over both), with the crown's dampers and
   broken zones. A clip's `"marks"` in the
   choreography (the server's timings: when a blow lands, a hit ring on the ground, when the body is removed) show on
   its timeline, so you can see whether the picture and the hit agree. A ring is `[forward, radius]` in blocks, or
   `{"bone": "maul", "radius": 2.6}` round that part hitbox's middle on the mark's frame, where the server aims it.
   The clip's effects play too (seeded, so a scrub shows the same burst), listed in a table that jumps to each.
   `?clip=`, `?t=` and `?view=` link to one frame. A mark's `note` (or `label`) names it in the timings table. Each
   boss's entry in the viewer's `MODELS` (`main.js`) lists its crack zones and ambient loops, and under `reveal` the
   bones its GeoModel hides outside the clips that use them (the Iron Harrier's afterburner and grapnel).
6. **Code:** the entity is a `GeoEntity` with a "move" controller (idle, walk) and an "action" controller whose clips
   are triggered by entity events (`*_CUE`), plus a looping controller per ambient clip (bones nothing else keys;
   the Regent's breath runs faster as it is hurt, by the controller's speed). A model that is a
   `BossGeoRenderer.GlowStrength` sets each bone's glow every frame, so a seam can flare and cool with its clip;
   a blow lands on its clip's impact frame through `FrontierBoss.windup`, so what you see is when it hits. The action controller's transition is **0**: GeckoLib blends into a triggered clip
   over the transition before starting it, so any blend puts every frame that much behind the server. Cuts are
   smooth all the same (Ian, 2026-12-03: "When animation cancelling for bosses, I'd like it to be smooth"): when a
   move is cut short (by another move, a stagger, a finisher, death) or ends onto the idle, the next clip plays at
   once and on time, and the jump eases off over a quarter second (`CutBlend.TICKS`). `BossGeoRenderer` does it for
   every boss with no code of its own (`CutBlendClient`: each bone either clip moves keeps the difference between
   where it was drawn and where the new pose puts it, and lets it go), and the server fades the cut move off the
   hitboxes the same way (`BossParts.play` cuts the move before; `stop` eases a clip off; a pose held under the
   moves, the Matriarch's hang, plays by `hold` and is never cut). The boss keeps
   the facing it had at the cue until its blows land, and a parted boss aims a blow where the model puts it:
   `BossParts.boneAt(clip, impactTick, bone)` is that bone's hitbox middle on the impact frame (the Regent's slam
   lands round its maul head), marked on the ground till it lands (`windup(ticks, GroundMark, land)`: the hit's edge
   and a ring filling out to it, server particles everyone sees). `BossFx.on(action)` plays the clips' effects
   keyframes on each client at the bone as drawn (`BossFxClient`; a hidden, broken bone throws nothing, a keyframe
   reached late is skipped). `BossGeoRenderer` draws any of them; each boss brings its `GeoModel` (bones its
   state shows or hides, a vane's yaw) and, if it is parted, `BossWear` for its broken zones.
7. **Damage cracks** (parted bosses; Ian, 2026-12-03: "damage cracks to spider across the models"): `bosses.py`'s
   `CRACKS` names the model's zones (every zone its `BossParts.Spec` has, weak spots too) and the bones the rest of
   the body cracks from, and `geo_cracks.py` cuts a crack map beside the skin (`<model>_cracks.png`): a fracture
   network cut in 3D and read onto every face, so a crack runs on across an edge, with each texel's alpha the damage
   that shows it. In game `BossCracks` draws the model once more through it with its own shader, each bone carrying
   its own damage (the body's by health, from 90% down to 10%; each zone's by its own hits alone, Ian: "Parts should
   have individual cracks and crack effects"), eased so new cracks spider out from the old over a second, their tips
   glinting. Every hit that deepens a zone's cracks chips its debris (`Zone.chips`, else the boss's) with a tick of
   its crack sound, louder at a third and two thirds; a boss has up to 32 zones (four bits each, two synced longs).
   When a part's cracks are full it is destroyed (Ian, 2026-12-03: "When a piece is at full damage it should be
   destroyed"): a breakable zone at its share, a weak spot (`Zone.weak`) once a fifth of the boss's health has landed
   on it (`BossParts.WEAK_SPAN`). Its bone hides, its `_stump` shows where the model has one, its hitbox goes, and the
   boss's `onPartBroken` throws its break. Slag and iron split into glowing fissures (`molten`), brass and other
   metals into dark splits with a lit lip, glass into pale fractures; light, cloud and cloth don't crack.
   `geo_cracks.py --preview OUT.gif` draws them growing, and the geo viewer's Damage cracks panel (boss health, each
   part's hits up to 15, destroyed, "Hurt it") draws them on the posed model, hiding a destroyed part as BossWear
   does. Under an Iris shader pack they draw through vanilla's dragon-dissolve type instead, lit by the pack.
   Damage reads from across the arena (Ian, 2026-12-03: "damage is not showing very well"): every crack is three
   texels wide (the crack, a lip below and to its right, a dark fringe round both), it shows early (a quarter of the
   way down the plates are already split), and past half damage whole cells gouge out near where it started.
   Living tissue is wounded, not cracked (Ian: "For organic parts of enemies; show damage as well"): hide, fur,
   chitin and flesh (`geo_cracks.ORGANIC`, or a bone's `"cracks": "wound"`) take slashes and claw rakes, a dark gash
   with a raw rim, bruising round it and blood running down, its fresh edge glinting red (a bone's `"blood"` names
   another ramp, an insect's ichor). Flags ride in each map colour's lowest bit: blue glows, green is wet, red
   never glints. Any monster can have all of this, not only bosses (Ian: "it should also have monster parts"):
   `PartedMob` gives an ordinary mob the same parts, cracks, wear and damage numbers as `PartedBoss` (both are
   `Parted`; their blows land through `PartBlows`), with its spec and break verbs beside it, as
   `SplinterlingParts` has the Splinter Matriarch's brood (pop the back crystal and it falls apart; each leg lost
   slows it).
8. **No flicker at the joints** (Ian, 2026-12-03): where two cubes overlap with their faces in one plane (a plate on
   an arm, a forearm in an upper arm, blocks round a ring), the depth test can't choose, and a swing about that plane's
   normal keeps it so. `bosses.py` runs `geo_zfight.py` on every model it writes. It gives such cubes different
   `inflate` steps of 0.06 px: the deeper bone stands over its parent, and otherwise the steps alternate like map
   colours. `geo_zfight.py MODEL --check` reports any fights left.
9. **Limbs break off, and the fight answers** (Ian, 2026-12-03: "make sure all the bosses are destructible, respond
   to the loss of limbs"). Every limb (a bone named as a leg, arm, claw, tail or wing: `geo_stumps.LIMB`) is a crack
   zone or sits under one. As it bakes, `bosses.py` gives each limb zone a `<zone>_stump` (`geo_stumps.py`): the root
   end of the limb's own cubes, two fifths out, with a torn, stepped face. It sits beside the limb, under its parent,
   so it stays when the limb hides, and it takes the limb's look, chipped where plated. What a loss costs is data
   beside the spec: `Limbs.declare(model, Limbs.builder().legs(slow, ...).kneels(slow, left, right,
   standing...).arm(zone, moves...).held(zone, moves...).tail(zone, slow, moves...))`. When a limb breaks (`PartHooks`, before the boss's own `onPartBroken`):
   - the boss reels (`FrontierBoss.reel`): 24 ticks, or 12 for a dropped tool. It holds its ground and facing and
     starts nothing; a blow already winding still lands.
   - a leg or tail slows it. The slows add up, to at most 70%.
   - the drawn body rocks back (`Cracks.flinch`) and leans 4° toward each lost leg's side, at most 14°
     (`BossGeoRenderer`).
   - a move is gone once every limb that makes it is lost. The boss asks `LIMBS.can(parts(), "tong_clap")` before it
     starts the move.
   - **A lost leg changes how it moves** (#2735; Ian, 2026-12-07: "destroying the slag regent's feet ... should cause it to
     fall over and crawl"; `boss/parts/Gait`, `Fall`). A biped's `Limbs.Stance` comes from its broken shins:
     - **On a knee** (`kneels`, one shin; Ian, 2026-12-04, #2093; `Kneel`): down on that knee (`kneel_<side>`), it
       hobbles (`hobble_<side>`): pushes off the good foot, the stump's knee dragging, the arm on the lost side planted
       as a crutch (`crutch_<side>`, `brace_<side>` at rest, on the base controller via `Gait.base`). The good foot
       never slides: the body comes forward only while it pushes, by exactly the clip's travel that tick (the gait
       file's `hobble` table, on the world clock), and waits on its knee while the foot steps through. It turns at most
       7° a tick and can't jump. A biped that doesn't fall (Vohr) goes onto both knees when both shins are lost
       (`kneel`, `drag`). The moves only a standing body makes (its `standing` list) are gone, and its close blow is the
       `kneel_strike` (20 ticks, `Kneel.TELL`).
     - **Fallen** (`falls`, both shins): every blow it was winding is called off and anyone it held let go
       (`dropBlows`); the strip it will land on is marked (`fallTell`, its own particle). The body is turned whole in
       Java, not in a clip, so the server's hitboxes lie where the client draws them (`Gait.turn`, `BossGeoRenderer`):
       it sways back on its stumps till tick 8, pitches over faster and faster, hits the floor at 24 (0.6× its attack
       to anyone under it, shoved out sideways, `Gait.land`), rebounds till 32, lies `downed` till 92 and pushes up onto
       its arms by 112 (`Fall`). Then it crawls: an arm reaches, plants and hauls, the other, the body lurching forward
       by exactly the planted hand's slide (the `crawl` table); each lost arm is a haul lost. It turns 2.5° a tick, has
       only the moves in its `falls(...)` list plus `prone_strike` (an arm raised off the floor and brought down far
       ahead, 20 ticks, only within 35° of its facing, `PartedBoss.strikeFromFloor`), shoves and is shoved by no one,
       steps up a block at most, seizes nobody, and its box is as low as it lies. Killed fallen, it sinks flat.
     `tools/textures/kneel.py` writes the knee clips for each biped (`BIPEDS`) and `gait.py` the fallen ones for each
     that falls (`FALLERS`), solving every planted hand and foot onto the floor from the model, and both write the
     model's gait file (`assets/<ns>/gait/<model>.json`: the fall's lift and shift by degree, the strides' travel);
     every spring, hang and steadied bone is kept out of those clips.

   What breaks today:
   - The Keeper's torch arm breaks at the elbow. Its flame arm, whirligig and tong clap end, and the torch goes out.
     Losing its tongs ends the cast throw.
   - The Matriarch's eight legs break at the femur and slow her; four gone drop her and keep her off her web and walls till the shatter regrows them (legs are her grip, [03](03-splinter-matriarch.md)). Her brood's legs
     do the same.
   - The Regent's maul ends the pummel and its ladle ends the fling. With the maul gone, its slam lands short and
     weaker, from the haft.
   - Vohr's blade leaves her the haft's reach; losing her spike, or the left forearm that throws it (#2095), ends
     Pierce.
   - The Keeper's, the Regent's and Vohr's shins break at the knee: one brings them down on that knee, hobbling (#2093).
     The Keeper can't vault; the Regent can't leap, and its fists, not a stamp, start its waves; Vohr loses her long
     step, pirouette, fouettés, arabesque and Turning, and chops from her knees every other turn. Both shins topple the
     Regent and the Keeper onto their faces to crawl, striking only from the floor (the Regent's waves start from its
     maul's strike); Vohr goes onto both knees.
   - The bosses still in drafts have their limbs as zones with stumps (#2094): the Mossback's six legs and whistle
     stacks, the Cannon Walker's and the Concord's shins, the Abbot's and the Concord's forearms, the Iron Harrier's
     talons and tail. Their losses are declared when their fights are built.
10. **No part passes through another** (Ian, 2026-12-03: "don't collide into themselves in animations").
    `bosses.py` runs `geo_unclip.py` on every clip it bakes:
    - It poses the model each frame as GeckoLib does, every cube an oriented box, and measures by separating axes how
      much deeper than at rest each pair of bones sinks in.
    - A bone and the cube-carrying bone above it share a joint and are never measured. Two bones that meet at a joint
      may dig in by half the thicker cube; any other pair, by a pixel.
    - Where a pair sinks in too far, the lighter limb turns at its nearest joints (up to three, at most 40°) by the
      least that clears it. The heavier one turns only where the lighter can't.
    - Each frame starts from its neighbour's fix and pays to leave it. The turns are then eased in and out over the
      frames around them, keeping a dodge one way apart from a dodge the other, and solved again. A pair it can't
      clear inside those limits stays, and the check reports it (#2161).

    Soft parts (glow, cloud, gel, smoke, liquid, leaves and cloth: `SOFT`) and bones hidden at rest (stumps, crack
    slivers, and the other looks in `bosses.HIDDEN`) don't collide, and a clip in `bosses.UNCLIP_SKIP` stays as
    drafted. Cloth cut from a material the body wears too is named by bone in `bosses.CLOTH` (the Archon's coat
    tail, #3151): left solid, it turns a leg off its planted foot each time it brushes a calf. `python3 tools/textures/boss_checks.py` reports what is left. It also checks that every boss is
    destructible: it has crack zones, its limbs are zones with stumps, its Java spec's zones match, and each limb
    zone's loss is declared. It fails a boss whose fight exists (`FIGHTS`) and lists bosses still in drafts, and gaps
    held under an issue (`LATER`), as todo (#2094).

## Boss omens (2026-12-03, #2039)

Ian: "For each boss as well, we need a tile entity that enters right into their summoning animation as well for
environmental cues." A **boss omen** (`exile_frontier:boss_omen`, `boss/omen/`) is an invisible block whose block
entity names a boss (`{boss: "exile_frontier:slag_regent"}`); each client draws that boss standing on it, facing the
way it was placed, through the boss's own renderer, so the omen looks exactly as the boss does (model state, glow,
the clip's particles and sounds). Nothing exists on the server: no AI, hitbox, music or loot.

- **Asleep** it holds the summon clip's first frame (the Regent knelt, the Ring sunk below its hang), drawn from
  96 blocks like a landmark. A player within 32 blocks wakes it: the summon plays, then the idle. Once that player is
  out of its sight it starts over asleep, so the next arrival sees it rise; it never resets where it can be seen.
- **Redstone**: a rising edge plays the summon again for everyone near (a pressure plate at a ruin's door).
- **How**: `client/BossOmenDisplay` keeps a copy of the boss that is never added to the level or ticked; it advances
  only the copy's `tickCount`, which is GeckoLib's clock, and starts the summon with `FrontierBoss.playSummon()`
  (the boss's own summon cue through `handleEntityEvent`, so the Ring's tolls and the Orrery's flash and held idle
  come with it). A new boss gets its omen by overriding `playSummon()` and adding its type to the creative tab's
  omen list in `FrontierRegistries`; the item (named "<Boss> Omen", hidden from the Ledger) draws the boss at rest.
- **Now**: the Tolling Ring, the Foundry Keeper (its summon clip came with its move to GeckoLib, #1967), the Slag
  Regent and the Gale Orrery.
- **Where they stand** (#2041): the Slag Regent's in the Undergarden landing, by the south wall facing the arrival
  (`FoundryBuilder.carveLanding`), over the Nether column where the Kindled Crucible calls it; the Gale Orrery's at
  every storm-watch in the Welkin (`SummitBuilders.stormWatch`, exile-wilderness), drawn 14 blocks over the rod where
  the Storm Lens raises it (the Lens doesn't work in the Welkin yet: #2044). The Tolling Ring's stands in every tuning
  tower (`TuningTowerBuilder`, exile-wilderness, #43): its block on the rubble at the tower's heart, the Ring drawn 4
  blocks over the tallest wall, where its crown hung. The Foundry Keeper needs none, sitting at its bench. Landings,
  storm-watches and towers built before keep none.
- **Stand**: `{stand: [x, y, z]}` draws the boss that many blocks from the omen's block, for a boss that rises where
  no block can be. The Orrery's omen sits on the dais beside the socket, since a block in the rod's column would keep
  the lightning off it. A builder in exile-frontier calls `BossOmenBlockEntity.show(type, stand)`; another mod sets
  the block by id and loads `{boss, stand}` into it (`Placer.data` in exile-wilderness).
- **Steps aside**: while a real boss of its kind is within 64 blocks the omen isn't drawn; back, it stays asleep until
  the player has been out of its sight, so it doesn't rise again over the real one's death.
- Not yet seen in a client: #2040.

## Finishers (2026-12-03)

Ian: "I'd like each boss to have finisher moves they can execute against the player as well." Every boss has one
seize-and-kill, used only on a spent player, with one tell on every rung (a crimson ring closing on the ground and the
marked player's own heartbeat) and its signature verb as a way out. [finishers.md](finishers.md) holds the shared rule
and every boss's finisher; `boss/BossFinisher` runs it for every `FrontierBoss`, `boss/BossFinishers` holds the
built five's (Rung Out, Spun Up, Cast in Place, Hammered, Apogee), and `BossFinisherGameTest` proves the grip, the kill
and the ways out. A boss's fight lands with its finisher row and a `finisher().free()` where its verb lands.

## Deaths and wipes (2026-12-03)

Ian: "When the player dies during a boss-fight, they have a 15 + (10 * how many times a player has died previously in
this fight) second timer to respawn. If all players are dead, then the boss despawns." Exile Core's
`bossfight/BossFights` runs it for every mob in `#exile_core:boss_fights`; Frontier lists its six built bosses there
(`data/exile_core/tags/entity_type/boss_fights.json`). The calls taken are in DESIGN-CALLS.md.

- **Who is in the fight**: anyone the boss targets, anyone it hurts or who hurts it, and every player within 32 blocks
  while it goes on (never spectators or creative players). It ends with the boss's death or unloading, a wipe, or two
  minutes with nobody of its roster within 32 blocks; the next fight counts deaths from nothing.
- **The wait**: a death in the fight holds that player's respawn 15 s, then 25, 35 and on (15 + 10 x their earlier
  deaths in this fight). The death screen's Respawn button is off and counts down ("Respawn in 25 s"); the server
  refuses an early respawn (`mixin/RespawnHoldMixin`) and keeps the press, so the player respawns as the wait ends.
  Every wait of a fight lifts at once when the fight ends.
- **The wipe**: nobody on the roster standing (online, alive, fighting). The boss despawns with a puff and the roster
  reads "Everyone fell. <boss> is gone." Its summon is spent; it is called again as it was first (a new summon item,
  the Archivist, an egg). Each boss clears what it built in its own `remove` (the Regent's fires and flues, the
  Matriarch's web). Fighting alone, a death is a wipe.
- **A boss joins the tag** once a wipe can't strand it: its call must bring it back after a despawn, or it is also in
  `#exile_core:boss_fights_reset` and answers a wipe with its own reset instead of despawning. Kaplan is the first: a
  wipe ends his fight and lifts its waits, and with nobody on the fight floor he kneels again, healed, his Span whole.
  The Wither and the Ender Dragon stay out ([#2078](https://github.com/cybersicilian/exilecraft/issues/2078), DESIGN-CALLS).

## Build order

1. **Merge `claude/frontier-art-14`** so the model kit (`Keys`, typed models, glow layers) is on main before any new
   model.
2. **Spike the riskiest unknown: BossParts + PoseTrack on the Tolling Ring.** Seventeen bosses need multipart
   hitboxes that match a posed model. Prove it on the ring and bells, with a GameTest that compares hitboxes to bone
   positions.
3. **Extract the core five from the built bosses:** FrontierBoss, BossArena, Telegraph + GroundMarks,
   AttackDirector and FightBlocks. Move the Ring, Keeper, Regent and Orrery onto them with no change in behaviour,
   proved by GameTests on tell ticks, spacing and leash. HollowCounter + DwellTracker comes with them, since all four
   have Hollow code.
4. **Finish the built four to their plans**, in rung order: the Ring (Hush, the Last Hour, linked bells), the Keeper
   (sluices: the first ArenaControl), the Regent (dampers: ArenaControl's held use) and the Orrery (ForceField, the
   bob part).
5. **The first-wave gates:** the Splinter Matriarch (needs #13's arena structure) and the Mossback Engine (Hold,
   flood-fill telegraph). Add the side bosses (Ooze Regent, Thrummother) once Ian gives them rows.
6. **The vanilla reworks**, starting with a spike on the Dragon's mixin and access-transformer route, because it
   decides how the Warden and Wither are hooked too. Then the Warden, Wither and Dragon (FallingStar arrives here).
7. **Act 9:** the Sapper Leviathan, the Crane Foreman and the Iron Harrier, then the Consort if it gets a row.
8. **The Reaches, one per release**, as the design doc plans, then the Hollow Star, the
   Echoes and the Archon.

Every boss, when its fight lands, also gets its **relic**: one boss-only gun part whose effect echoes the boss's
signature verb and whose flavour line is its lesson in five words or fewer. Add a row to `RELICS` in
`mods/exile-tinkers/tools/gen_gun_forms.py` and re-run it (docs/gun-forms.md, Relics). Ten have theirs: Last Toll, Quenchbore, Damper and
Leeward (#729), Rimshot (the Selenarch), Gape (the Ooze Regent, #3138), Fellshot (Kaplan, #3133), Footlight (Vohr Ym
Terat, #2069), Ploughshare (the Mossback Engine, #3096) and Tally (the Thrummother, #3093).

## Open questions for Ian

**Defaults applied 2026-11-29 (#566), Ian to confirm.** Agents settle these with defaults (AGENTS.md, "Boot tests
paused"). Across the ladder:

1. **First-kill core and drops: one per player present** at the kill, so no one in the group goes without.
2. **The side bosses are optional side rungs**, each with a core and a gate: the Ooze Regent at 1b, the Thrummother at
   2, the Gleam Consort at 9 (the Prism is its core). Nothing past them waits on them.
3. **Rung 5 and up have three phases** (#181), Dissonant on top.
4. **The built slag wave is cut**, as both plans recommend.

Per boss, each question takes the plan's recommended option; where a plan had none, the default and its reason are at
the top of that plan's Open questions (06's Great Casting copies the current target; 08 adds no new material; 15
stamps a one-floor Delving House; 16's Key of Motion is one per player; 17's monument crumbles). The questions as the
planning pass left them follow.

**Across the ladder (answer once)**
- First-kill core and drops: one per player present (most plans) or one per kill, shared? Asked by 01, 02, 05, 06, 07, 10, 16.
- Roster rows: the Ooze Regent, the Thrummother and the Gleam Consort have no row. Give each a core and a gate, or leave it out.
- Rung-5+ phases: #181 says three, the Bosses table says two plus Dissonant. Asked by 07 and 08.
- The built slag wave: cut it (01 and 07 both recommend), or keep it as an unjumpable gapped wall?

**01 Tolling Ring**
- Model: grow to 6 blocks with tenor and chain (new texture and parts; recommended), or keep 4 blocks and add the tenor.

**02 Ooze Regent**
- Regent's Nucleus opens: slimesteel alloying in Act 1-2 (recommended), Tinkers slime gear, or nothing (trophy side boss).
- Row: optional side rung 1b (recommended), or a required rung between the Ring and the Matriarch.
- Name collides with the Slag Regent: rename to The Sounding Pool (recommended) or The Ooze Sovereign, or keep it.

**03 Splinter Matriarch** (settled 2026-12-03: Ian confirmed the fixed hollow, kills cost her, and Unbinding)
- Arena: a fixed terraced heart-hollow at every Discord Heart (needs #13 worldgen; plan), or whatever chasm the third heart is in.
- Shatter payoff: killed fragments take her health (up to 12%; plan), they only delay the reform, or survivors heal her.
- Shardglass role: Unbinding (x2 vs tethers and shields, holds halved; plan), or a 30% burst cap on armor.

**04 Thrummother**
- Third movement: Thrum as a push with no stun (plan), a Dissonant-only slow on still players, or a fourth dance variant instead.
- Material: Amberwax with Waggle (plan), Chitin heads, or both.
- Summon: the Uncapping Knife (plan), an offering in the comb, or both.

**05 Mossback Engine**
- Verdigris trait: sun-fed, stronger in daylight (C3), or regrows durability in sunlight (materials table).
- Piers: break after two flips (plan), never break, or break with the Burn-off rebuilding one.

**06 Foundry Keeper**
- Hollow: it learns the sluices (plan), it keeps "stand still and it pours where you stand" minus the untold leap, or both (breaks the one-counter rule).
- Keeper's Crucible: one per participant, or one per kill plus a Scorchsteel recipe.
- The Great Casting copies the tool of: the top-damage player, the summoner, or the current target.

**07 Slag Regent**
- Regent's Ember: one per player (plan), or one per kill.

**08 Gale Orrery**
- Falls: the rim catch in every mode (plan), or lethal falls in Dissonant and Hollow.
- Material: Galebrass with Ballast, or no new material (the Gimbal is the reward, Sailcloth the drop).

**09 Warden**
- Shrieker Warden: a vanilla hazard with no drops (plan), shriekers call only Listener buds, or they call the boss unleashed (not recommended).
- Size: scale 1.25, 3.6 blocks (plan), or vanilla's 2.9.
- Darkness: none, with dimming lanterns (plan), or vanilla Darkness in phase 2 with brighter tells.

**10 Wither**
- Summon: the vanilla pattern on the Tithe Court dais (leaning), or plus a crafted Tithe Frame. #127's Ignitium note is stale.
- Nether Stars: one per player up to four, or one per kill.
- Act 7 material: keep Tithebone (Denying: no healing for 60 ticks), or only star grit for the alloys.

**11 Ender Dragon**
- Entity: keep vanilla's and drive it with mixins and an access transformer (recommended), or register our own.
- Respawn mid-fight: on the End platform (recommended), or at the Overworld bed.
- Create on winches: a shaft at 128 RPM or more counts as one cranker (recommended), hands only, or no cap.

**12 Gleam Consort**
- Gleam gel clashes with Deeper and Darker's item: rename ours (star glaze), rename theirs in the pack lang, or drop theirs (not recommended).
- Core: the Prism is the core (plan), or a separate Act 9 core plus the Prism.

**13 Sapper Leviathan**
- The Mossback tie: the First and Last Heresy, named in both bestiary pages (plan), or unrelated.
- The Pilot: still found in this hangar's crew room (plan), or moved to another hangar.

**14 Crane Foreman**
- The work order needs a titanium alloy sheet (plan), or motes and nethersteel only.

**15 Iron Harrier**
- Its material slot: none, its engine's Resonant motes instead (plan; engine bronze was cut, C8), or aluminium
  airframe sheet once the ladder gives it a source.

**16 Escapement**
- Banking in a lock: x1.25 capped at 2% (plan), x1.0, or no damage.
- Falling off the dial: the catch ring and lifts (plan), a fatal fall, or a grille rim in every mode.
- Key of Motion: one per world, or one per player at a first kill.

**17 Crucible Wyrm**
- Riders: stand on its back with a RideSurface (crouch to hold through a roll), or vanilla passenger seats per bead.
- Monument: leave the set body as about 360 minable kiln-glass blocks, or crumble it after 6,000 ticks.
- The Annealer (citadel mid-boss): keep snapping its tails, or give it the quench and move the Keeper or the Regent off water.

**18 Arc Tyrant**
- Pre-grounding: allowed, with Backfeed punishing grounding everything (plan), or breakers locked until a leader starts.
- Failed Crown Charge: 40% to anyone off a latched stand and an earlier retry (plan), a wipe, or no damage and a 5% heal.
- Spires: 24-block perches, so melee waits for earthings (plan), or 12 blocks, reachable with wings.

**19 Prism Choir**
- Mirrors: aim in 8 facings (plan), bounce by true angle, or aim for the boss and bounce for the Reach doors.
- Failed Octave: surviving bells Solo in phase 3 (plan), the Octave repeats every 300 ticks, or a 60% wipe-check.
- Material: Prismium with Lit (plan), or a Choir glass binding that splits buffs (may collide with Shardglass).

**20 Hollow Star**
- Health: only carried stars lower the bar (plan), half weapons and half stars, or stars as a bonus.
- Resonance drink: only through Hollow motes (plan), global (quarter mana regen, half gear), or global in Hollow only.
- After the first kill: the Cannon refires for the repeat table (plan), or once per world, refought only in the Recurrence.

**21 Echoes**
- Fight size: 3 phases, 5 to 6 minutes each (plan, after review), or the Reach bosses' 6 to 8 minutes.
- Gate: any order, with the pod opening on the Hollow Star (roster), or the Archon needs all three Echo Cores.
- Afterlight material: Echo glass as Starforge fuel (plan), afterglass (holding a blow), or nothing.

**22 Archon**
- Summon: the hatch opens on the Hollow Star with the Echoes optional (roster; plan), or the three Echo Cores set in the pod's panel (changes the roster's gate).
- Length: 8 to 10 minutes, 3 phases (plan), or Hollow Star length with 4 phases.
- Put-back: position and health both ways (plan), position only, or health only upward.

**25 Concord Engine** (to be re-planned for the new trio, #2074; these questions are the old plan's)
- Where it sits: an optional Act 9 capstone, open once all three engines have fallen, that gates nothing (plan), the real rung 9 boss with the three as its first wave, or a Recurrence or Afterlight encounter only.
- What it opens: nothing beyond its drops (plan), or a CelesTech or Act 10 Reach shortcut.
- The name: *The Concord Engine, Threefold Colossus* (plan), or Ian's own.
