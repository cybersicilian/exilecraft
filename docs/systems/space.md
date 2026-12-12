# Space, the Moon and the Act 9-10 endgame

Status page for one system (Ian, 2026-12-11: one lane per system, aimed at 100%). The roadmap rows are
`docs/progression/plan-100.csv` (Kind=System, Item "Space, the Moon and Act 9-10 endgame"). Design lives in
[moon-roads.md](../progression/moon-roads.md) (the three roads up), [acts-8-10.md](../progression/acts/acts-8-10.md)
(Act 9's strands and nodes), [act-10-reaches.md](../progression/acts/act-10-reaches.md) (the Reaches, the stabilizer,
Prismium, the Lens), [eldritch-end.md](../progression/eldritch-end.md) (the rifts and the broken world) and
[stellar-cannon.md](../stellar-cannon.md).

## What the system is

Everything above the sky and after it. **Act 9, the Orbital Age:** the titanium rocket (Cosmonautics,
`rocketnautics`), orbit (`rocketnautics:deep_space`) and the Moon (`rocketnautics:moon`), reached three ways (rocket,
a portal bound to a Moon lodestone, AE2 spatial IO); suit air (Create backtank or the Tinkers oxygen tank, drained by
`SicknessSources`); sealed Moon homes (#1075); the seven Moon fauna (`exile_frontier/moon`); the Surveyor chase
(#1206); carbide and the sintering furnace (#3294). **Act 10, the Starfire Age:** the Lodestar, rifts erupting after
the Selenarch (`exile_frontier/reach/RiftEruptions`), the rift stabilizer, the four Reaches (Stillwork, Glassmelt,
Strikefields, Long Noon), Prismium and the Starlit Lens, the Reach residents, the Pyrrhium coils, the Stellar Cannon's
frame, keys and shot, and the broken world. **The end goal** is the Star Brought Home (#3226, Ian's pick): complete
when the Hollow Star falls.

Not this lane: the Hollow Star fight and the ending's pieces (bosses thread, #2296, #3200, #3220), the Reach and
Act 9 bosses (bosses thread), the Dissonance's look and content (its own thread), the route wiring in
`tools/stages/spine.json` (progression lane), Draconic Evolution and Avaritia (#3247).

## 100% means

| # | Outcome (checkable) | Status |
| --- | --- | --- |
| 1 | The Moon's Act 9 rows settled: roads, suit air, sealed homes, fauna, the Surveyor, loot and ores (#943) | Roads built (moon-roads.md); seven fauna with pages, Systema and spawns (3baa5d57, e5e6799e); Surveyor closed (#1206); sealed homes closed (#1075). Ores and loot settle on #943 (Antigravity row); moonstone's source is #3263 |
| 2 | Act 9's make step: carbide only from the sintering furnace, and the drill head that takes it | #3294 (Antigravity lane, `antigravity` label); the drill head is Ian's call #3295 |
| 3 | Act 10's door and Reaches: rifts erupt, the stabilizer holds one, four Reach dimensions, Prismium, the Lens, residents | Landed by lane-reaches (84f865ea, 79181a22, b6fb1d94; #2286 #2378 #2284 #1074 closed). Each Reach's own build is #3299-#3302; sprites, foci, ladder cells #3303 (Antigravity) |
| 4 | The Stellar Cannon: frame from the three cores, four keys, the shot; the Pyrrhium coils | Cannon landed (949188c1, lane-cannon); coils #448 / #3297 (Antigravity); icons #3298 (art) |
| 5 | Found rifts on the star chart (#3352) | Done 2026-12-11, uncompiled: `reach/RiftFinds` keeps open overworld rifts and each player's finds (within 24 blocks), `reach/client/RiftMapLayer` marks them on the atlas and minimap with the star chart's SKY layer |
| 6 | The rift's full life: spill, seal verbs, scar, the Draw, drift, Act 8 and 9 rifts (#2377); the broken world (#2379) | 2026-12-11, uncompiled: rifts spill matter onto natural ground, an echo shard seals one (stand-in verb), closing turns the matter to scar, the Draw sounds each random tick, Act 10 rifts lift loose ground that falls home on close (`RiftDrift`), brief rifts open in the End after the Dragon and at night in Act 9; `RiftGameTest`. Music detunes near a found rift. Left: the catch-up cap (#2377), the cracked sky with its moving light (#2379), the see-through window and look (#1572) |
| 7 | Act 9-10 roster: the Strikefields forms (Sparkcur, Stormhound, Coilgnaw) | Moon half done; Strikefields half on #2654 (needs-ian, now unblocked by #2286's close; the Strikefields' own mobs are also in #3299) |
| 8 | Wired into progression and the Ledger: Act 9 and Act 10 tab nodes; the core route's Moon home, Air Lure, Lodestar, Reach and Cannon steps | Nodes exist (4b1cf09f, 7069c059, c2757ee9); route wiring is the progression lane's (#3228; landing step #3200) |
| 9 | Docs current: moon-roads.md, act-10-reaches.md, this page | Current 2026-12-11 |
| 10 | Compiled and seen in game: the Moon trip, a rift found and stabilized, a Reach entered, the Cannon fired | Waits on Ian's build (#2378's checks moved to #2379/#3303; #943 close when seen) |

## Ian's calls in this system

- #3295: which Act 9 drill head takes cemented carbide.
- #3002: the hangar Cast Lock key material and the Iron Harrier's Tinkers material.
- #2654: build the Strikefields forms as roster.json has them, or fold them into #3299's Strikefields build.
