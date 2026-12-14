# Wreck and passives

Ian, 2026-12-07: "Certain bosses, like the Slag Regent, should be more destructive. Also, bosses should have passive
behavior as well."

Two shared pieces answer it, both run by `boss/FrontierBoss` for every Frontier boss:

- **Wreck** (`boss/BossWreck`): what a boss does to the standing ground. Its blows crater the floor and breach walls,
  its body wades through what is in its way, and its field (heat, frost, rot) changes the ground round it.
- **Passives** (`boss/passive/`): what a boss does on its own, every tick it stands, with no wind-up and no blow:
  footprints, a field, wading, and a round it walks at rest. Kaplan's plan already had one (Ember Wake, his burning
  footprints in Flare); every boss now gets its own.

## The rules

1. **A passive is always shown.** It reads at a glance (a glow, a puff of the boss's own particles, a sound, a change
   in the ground) and never deals damage nobody can see coming. Footprints glow; scorched ground smokes as it turns.
   A passive that hurts does it the way Kaplan's does: plainly drawn, and the answer is where you stand.
2. **Two stances.** A passive runs at rest (nobody to fight: the boss goes about its life in its hall), in the fight,
   or both, and may wait for a phase (the Regent's slag wake starts at the shed). The reveal, a hit-stop and the
   death hold every passive.
3. **At rest it is at work.** A boss with nobody to fight walks its round (`Tend`) and does its chore at each post: a
   player who comes in finds it stoking, grazing, rehearsing, not standing by the door.
4. **Wreck grades.** A blow breaks blocks no harder than its grade (stone 1.5, deepslate 3, an iron block 5) and any
   of its own arena's floor the grade names. Three bands: **none** (it leaves the ground alone), **light** (it wades
   through soft blocks and its field changes the ground), **heavy** (its blows crater the floor and breach walls too).
5. **Never touched:** air and fluids, blocks with a block entity (chests, machines, a boss's own devices), blocks no
   tool breaks, `#exile_frontier:boss_proof` (the vanilla wither- and dragon-immune lists, the Thrummother's comb),
   and the boss's levers (the Regent's flue stacks). Mob griefing off, a boss breaks nothing. One exception: the
   arena floor a grade names (rule 4) goes even when it is boss-proof, since the forge's stone is on the
   wither-immune list and the Regent's slam cuts it all the same.
6. **Mending.** Everything a boss changes is noted with what stood there first. A wipe, a reset or a discard mends it
   all, so a second try meets the same ground. A kill mends only the arena's built stone (`#exile_frontier:arena_built`,
   the forge's foundry stone and kin), so a won fight leaves its scars on the wild ground round it. A cell a player has
   built over since is left alone. Nothing broken drops anything.
7. **Destruction never takes the counterplay away.** A wall that stops a blow is broken by it at most once ("a wall
   saves you once"); a crater is stepped so it can be climbed out of; levers are never broken.

## The pieces (`boss/passive/`)

| Piece | What it does | Built for |
| --- | --- | --- |
| `Wake` | Finds each footfall on a new cell, both feet of a wide body, and runs the boss's step there | The Regent's slag footprints; Kaplan's Ember Wake |
| `Trample` | Breaks what stands in its body's way as it walks, up to its grade; never its floor | The Regent; any heavy walker |
| `Scorch` | A field round its feet: every few ticks some cells turn (snow to air, nylium to netherrack), each with a puff | The Regent's heat; a frost, a rot, a wind |
| `Tend` | Its round at rest: post to post, a dwell and a chore at each | The Regent stoking its flues |
| `Shed` | A look-only passive: its own particles every few ticks from its body, feet, top or a ring, with a sound | Every boss's at-rest and fight tells |
| `Passive.when` | Narrows any passive to a stance or a phase (`resting()`, `fighting()`, `fromPhase(n)`) | All |

A boss lists its passives once (`passiveList()`); `Passives` ticks, saves and ends them. A boss's craters and breaches
call `wreck()` (`crater`, `clear`, `smash`, `alter`). `BossWreckGameTest` proves grades, block entities, the two
mends and the player's block left in place.

## The roster

Built: the Slag Regent in full (`RegentWreck`). The Tolling Ring, Ooze Regent, Splinter Matriarch, Thrummother, Mossback Engine, Foundry Keeper, Gale Orrery and Selenarch list their rows from `boss/passive/PassiveRows` (#2717), with `Shed` for look-only passives (a boss's own particles from its body, feet, top or a ring on the ground) and `PassiveRowsGameTest`. The rows' second cut (2026-12-13, #2717, not compiled) filled what the first left light: the Ooze's trail is a gel (`GelTrail`: slick cells that drip, slow whoever stands on them, and dry in 100 ticks); the Matriarch's shed splinters land as small amethyst clusters through her wreck (`BossWreck.lay`, at most 16 a fight, never within two blocks of a peg or the knot, gone with a wipe); the Tolling Ring's shiver runs once for each toll it strikes; the Orrery's gusts put out lit campfires in place (they hold a block entity, so they stay out after a wipe); the Keeper walks a `Tend` round between its bench and basin; the Thrummother's hive patches four comb posts in turn (she stays put: it is the hive's chore); Vohr Ym Terat lists her row, and the seats of the dead applaud a reap that takes someone (`PassiveRows.applause`). The Selenarch's charges already break placed blocks through `SelenarchGuard.smash`. Kaplan's Ember Wake is his own (`boss/kaplan`). Every plan (`NN-*.md`) carries its row as a "Wreck and passives" paragraph at the end of its
Summon and arena section, checked against its counterplay (#2718; rows changed for a plan's reason are in DESIGN-CALLS,
"Boss plans take their wreck and passives rows"). The built bosses' code takes them in under
[#2717](https://github.com/cybersicilian/exilecraft/issues/2717). The superseded Siege Loom, Cannon Walker and Drill
Abbot carry none.

| Boss | Wreck | At rest | In the fight |
| --- | --- | --- | --- |
| The Tolling Ring | none: it can be called beside a base, and its fight never changes terrain | Tolls the hour, once a game hour, heard across its valley | Each toll shivers the ground: a ring of dust runs out from the anchor, loose snow and leaves shed particles; nothing changes |
| The Ooze Regent | light: dissolves leaves, plants, wool and carpet it slides over | Drinks: settles into its pool, which rises and falls as it sips | A gel trail where it slid, plainly wet, that slows and dries in 100 ticks |
| The Splinter Matriarch | none | Spins: re-lays the spiral between her strands | Shed splinters land as small chiming crystal clusters, never on a terrace or by a peg |
| The Thrummother | none (her comb is boss-proof) | The hive works: drones carry wax and patch the comb | Her hum warms the comb: honey drips from the dome in plain drips, never on the dial's lines |
| The Mossback Engine | light: rolls through plants, fences and saplings | Sleeps in its mound, whistles puffing; the moss round it grazed bare in patches | Moss sloughs off its back where it walks (look only) until the Burn-off |
| The Foundry Keeper | none: its hall is Foundry stone; sluices are levers | Pours at its casting bench: ladle to casting basin, the cast hissing in the quench | Its heat shows in the floor: the lava channel's grates glow with its heat and flare white with it |
| **The Slag Regent** | **heavy** (built) | **Walks its four flues and throws each damper open** | **Wades through anything softer than stone; its heat scorches the ground within 4.5; shed, it leaves molten footprints** |
| The Gale Orrery | light: its wind strips leaves, snow layers and loose plants; crags and pins spared | Its rings turn to the true sky, following sun and moon | Its gusts blow out candles and campfires within its rings; torches stay |
| The Warden | light, its field only | Listens, sniffs and settles; plain sculk creeps from where it stood, never over wool | Vanilla's darkness is its passive |
| The Wither | heavy (vanilla); the court is boss-proof and the bridge mends | Hovers over the dais, heads turning to watch the gates | Ashen ground: soil beyond the court turns to soul soil; furrows and post plates never |
| The Ender Dragon | heavy (its plan's toppled pillars and ridges; body breaks placed blocks only) | Lies coiled round the exit portal, breath misting | Vanilla's breath pools |
| The Gleam Consort | none | Settles in its gel bed, veil drifting | The ender slime grass dims in a ring round it (look only) |
| The Sapper Leviathan | heavy, in the spoil only | Dozes coiled in its stall, hull steaming | Undermine: the spoil behind it slumps into a trench, marked as it cracks; never across the gouge ring |
| The Crane Foreman | light: knocks scaffolding and placed blocks down; girders and frames spared | In its bay, swings girders from rack to rack | A white tally chalked on the sand where a blow landed, never a head's glyph |
| The Iron Harrier | none: eyrie stone; nets, ladders and rails spared | Roosts at the shaft's top, preening, rust drifting down | Its downwash rings dust off the deck; its shadow runs ahead of each stoop |
| The Selenarch | light: its charges break placed blocks; the Shelf is protected | Stands as a statue on the crater floor, dust sloughing from it | Each step throws up regolith dust that hangs in the low gravity; no dents |
| The Concord Engine | heavy: the worm and the crane's feet trample placed blocks and the Wrecking Swing breaks them; stacks, frames, galleries, the cradle and trenches spared | Its three engines idle in their bays: plates rasping, the lamp sweeping, a wing preened | Its couplings vent steam as they strain |
| Vohr Ym Terat | none (lights-out is an attack, not wreck) | Rehearses a routine alone on her stage | The seats of the dead applaud a reap that takes someone, and stay silent at one that misses |
| The Escapement | none | Ticks: clocks near it keep its time | Falling sand and water within 6 hang still |
| The Crucible Wyrm | heavy (its plan's breaches and phase-two decks) | Coiled under the glass at the basin's centre, glow pulsing | Its wake glows: the glass it swam through boils bright for 60 ticks, never solid |
| The Arc Tyrant | none: charged copper | Conducts a storm over its throne spire | Players' lamps and torches near its perch flicker before each strike; caps and breaker lamps never |
| The Prism Choir | none | Sings scales; light walks across the walls | Glass near it rings with its hymn, never a mirror or the floor |
| The Hollow Star | light: its pull drags dropped items and placed blocks; rubble and outcrops never move | Draws dust and dropped items slowly in | Loose dust streams toward it, showing the Draw |
| Kaplan | heavy, through the bays only (built: bays fall) | Kneels before the empty throne, smoke drifting | Ember Wake (from phase 3) |
| Anu | none | Weighs at the altar before he sinks; the Assessors' eyes follow you | Sand blows from his wrappings where he walks |
| The Dread Lich | none | Walks his grave rows, reading names, lids rattling | Ash drifts from his robes, a pale trail; the floor never changes |
| The Dread Queen | none | Holds court; the stabled horses stamp, the knights stand to | Candles near her gutter low, never out |
| The Hundredcar | none: it swims without changing the ground | none: it dives away when nobody is left | Its crest of dust over every car |
| The Afterlight four | none | The Archon lies in the twelfth pod; the echoes replay their last fight | Frost runs the Archon's lanes at each Count; the Echoes none beyond their verbs |
