# Exile Legends

The living world, for the Exilecraft pack (NeoForge 21.1, Minecraft 1.21.1). Design: the design document's
Living world tab (https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm#7ee4cf99-8f62), tracked in #153. Dwarf Fortress
gave the rules that make stories; the content is our own, in the Starfall's voice.

Legends sits on top of Exile Core, Commons and Frontier and reads their systems; nothing depends on it. Nothing in it
ticks per block or per entity: features ride Commons' daily step, event hooks, slow per-player checks, or a one-time
job at world creation.

| Package | Idea | What it does |
| --- | --- | --- |
| `chronicle/`, `world/` | 1 | The Chronicle: append-only record of what happened (majors kept, minors capped), lore-voice dates, data templates in `data/*/legends/chronicle/*.json`, `/legends chronicle` |
| `hooks/` | 1 | Boss kills, player deaths and Iterations, first wakes into the Chronicle; place names |
| `book/` | 1 | The Chronicle as a book item (vanilla book screen) |
| `memorial/` | 1 | Memorial stones and plaques carved with a chisel from nearby entries |
| `storied/` | 2 | Maker's marks, deeds, earned names; the display case |
| `folk/` | 3 | Townsfolk traits, likes, memories and ties; the Census Board; black moods, and `Breaks` said a day before (walk out, come to blows, drink the stores; `docs/exile-ai.md` § The pace) (`/legends folk`) |
| `family/` | 3 | Marriage by Betrothal Ring, household pregnancy, births through Commons' `Settlement.bear`, coming of age, and a family tree that outlives death (`exile_legends_family`). Rules in `FamilyRules` (#674). A player's grown child takes the Command Post's orders from their parent: sneak-use with an empty hand cycles follow, stay and their own life (`ChildOrders`, `ChildFollow`, #3357) |
| `talk/` | 3 | Sneak and use with an empty hand on a townsperson: a talk parchment whose options are data (`legends/talk.json`: id, order, conditions); the actions are in `TalkActions` (#674) |
| `dead/` | 4 | Coffins, graves and tombs, headstones, shades of the unburied |
| `roads/` | 5 | Travelling merchants who work circuits between linked towns (named, with a purse, goodwill and a half-day stay at each square; they replace the wandering trader), refugees and pilgrims; all drawn by Commons' folk renderer. Design: `docs/townsfolk-and-merchants.md` |
| `raids/` | 6 | Raid bands with named leaders that learn a trick and return; lairs; trophies (`/legends raid`). A town's size, smoke and riches draw them (`ThreatPressure`), eased while it is hurt, and the Chronicle says which |
| `raids/invasion/` | 6+ | Terraria-style invasions: unlocked by a world flag, heralded the night before, waves from different sides under a boss bar, breachers that break doors and planks, victory sets `invasion/<id>`; data in `data/*/legends/invasions/*.json`, design in `docs/invasions-and-command.md` (`/legends invasion start\|herald <id> <town>`, `stop`) |
| `pace/` | 6+ | One tension per town (exile-rules `story.Pacing`): raids and invasions ask it before they start, disasters count toward it; design in `docs/exile-ai.md` § The pace |
| `record/` | 7 | The Founding Record: the sixty years before the Wake, bound to real sites; authored lore books (`/legends record`) |
| `calling/` | 8 | The Calling: a crafter's list, a deadline, a relic with one verb |
| `reeve/` | 9 | The reeve's asks on a notice board |
| `vermin/` | 10 | Rats at open food and garbage; cats and traps; predators follow thinned herds |
| `seep/` | 11 | Wet stone and seeps that flood tunnels until sealed |
| `heat/` | 12 | Fire and lava read a material heat table (event-driven, config `exile_legends-heat.toml`) |
| `wanderers/` | 13 | One generated wanderer per deep band, with a lair (`/legends wanderers`) |

Pure packages hold the rules with no Minecraft types and have JUnit tests. Build from the repo root:
`./gradlew :exile-legends:build` and `./gradlew :exile-legends:test`; GameTests (invasions) with `./gradlew :exile-legends:runGameTestServer`. Follow-ups: #171-#173, #175-#177.
