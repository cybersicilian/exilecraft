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
   and the boss's levers (the Regent's flue stacks). Mob griefing off, a boss breaks nothing.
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
| `Passive.when` | Narrows any passive to a stance or a phase (`resting()`, `fighting()`, `fromPhase(n)`) | All |

A boss lists its passives once (`passiveList()`); `Passives` ticks, saves and ends them. A boss's craters and breaches
call `wreck()` (`crater`, `clear`, `smash`, `alter`). `BossWreckGameTest` proves grades, block entities, the two
mends and the player's block left in place.

## The roster

Built: the Slag Regent. Every other row is the proposal its plan takes in when it is built or next reworked
([#2717](https://github.com/cybersicilian/exilecraft/issues/2717) for the built bosses,
[#2718](https://github.com/cybersicilian/exilecraft/issues/2718) for the plans).

| Boss | Wreck | At rest | In the fight |
| --- | --- | --- | --- |
| The Tolling Ring | light: its tolls crack glass, panes and lanterns within 8 | Tolls the hour, once a game hour, heard across its valley | Each toll shivers the ground: loose snow and leaves drop |
| The Ooze Regent | light: dissolves leaves, plants, wool and carpet it slides over | Drinks: settles into its pool, which fills as it sips | A gel trail where it slid, plainly wet, that slows |
| The Splinter Matriarch | none | Spins: re-webs the lines between her perches | Shed splinters grow into small chiming crystal clusters where they fall |
| The Thrummother | none (her comb is boss-proof) | The hive works: drones carry wax and patch the comb | Her hum warms the comb: honey drips from the ceiling in plain drips |
| The Mossback Engine | light: rolls through plants, fences and saplings | Grazes: crops the moss and grass round it to bare ground, its vents puffing | Moss sloughs off its back where it walks, ground its vines can grip |
| The Foundry Keeper | light: its tongs wrench doors and bars aside in its path | Walks its cell block, rattling its keys at each door | Lockstep: doors and trapdoors within 12 slam shut as it passes |
| **The Slag Regent** | **heavy** (built) | **Walks its four flues and throws each damper open** | **Wades through anything softer than stone; its heat scorches the ground within 4.5; shed, it leaves molten footprints** |
| The Gale Orrery | light: its wind strips leaves, snow and loose plants | Its rings turn to the true sky, following sun and moon | Its gusts blow out torches and candles within its rings |
| The Warden | none beyond vanilla | Listens, sniffs and settles; sculk creeps from where it stood | Vanilla's darkness is its passive |
| The Wither | heavy (vanilla) | none: it is summoned into the fight | Ashen ground: soil it passes over turns to soul soil |
| The Ender Dragon | heavy (vanilla, dragon-immune spared) | Circles the island | Vanilla's |
| The Gleam Consort | none | Waits at the altar, veil drifting | Flowers and grass wilt in a ring round her |
| The Sapper Leviathan | heavy: bores through stone along its path | Dozes in its trench, hull steaming | Undermine: the floor behind it slumps into a trench, marked as it cracks |
| The Crane Foreman | light: knocks scaffolding and stacked crates down | Works the yard: lifts and stacks crates from post to post | Its chalk marks stay on the floor after a blow lands |
| The Iron Harrier | light: its downwash strips leaves and snow under it | Perched in its mews, oiling its sails | Its shadow runs ahead of each stoop |
| The Selenarch | heavy: its steps crack the regolith into dents | Stands as a statue, dust sloughing from it | Each step leaves a dent that holds it if pushed toward the edge |
| The Concord Engine | heavy: tramples what is in its way | Idles, pistons ticking | Its couplings vent steam where it stands |
| Vohr Ym Terat | none | Rehearses a routine alone on her stage | Her shadow lingers where she danced (built: it breaks what it passes) |
| The Escapement | none | Ticks: clocks near it keep its time | Falling sand and water near it hang still |
| The Crucible Wyrm | heavy: burns through and melts sand to glass in its path | Coiled in its kiln, glow pulsing | A glass wake where its body passed |
| The Arc Tyrant | light: scorches grass, flickers lamps | Conducts a storm over its spire | Lamps within its reach flicker before each strike |
| The Prism Choir | none | Sings scales; light walks across the walls | Glass near it rings with its hymn |
| The Hollow Star | heavy: its pull tears loose sand and gravel toward it | Draws dust and dropped items slowly in | Loose blocks slide toward it across the floor |
| Kaplan | heavy (built: bays fall) | Kneels on his spawn, smoke drifting | Ember Wake (Flare, in his plan) |
| Anu | none | Holds court on his throne; his attendants bow | Sand blows from his wrappings where he walks |
| The Dread Lich | none | Walks his grave rows, reading names | Soil near him turns to soul soil, where the dead rise |
| The Dread Queen | none | Holds court; her guards stand to | Candles gutter out round her |
| The Afterlight four | none | The Archon waits, mirroring whoever comes in; the echoes replay their last fight | Their own plans' |
