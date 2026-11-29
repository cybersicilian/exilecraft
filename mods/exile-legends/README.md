# Exile Legends

The living world, for the Friendsgiving 2027 pack (NeoForge 21.1, Minecraft 1.21.1). Design: the design document's
Living world tab (https://claude.ai/artifact/Ujt8iJHEGp1DKJyh1uttep#7f9819ff-0ffa), tracked in #153. Dwarf Fortress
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
| `folk/` | 3 | Townsfolk traits, likes, memories and ties; the Census Board; black moods (`/legends folk`) |
| `dead/` | 4 | Coffins, graves and tombs, headstones, shades of the unburied |
| `roads/` | 5 | Peddlers, refugees and pilgrims between linked towns |
| `raids/` | 6 | Raid bands with named leaders that learn a trick and return; lairs; trophies (`/legends raid`) |
| `record/` | 7 | The Founding Record: the sixty years before the Wake, bound to real sites; authored lore books (`/legends record`) |
| `calling/` | 8 | The Calling: a crafter's list, a deadline, a relic with one verb |
| `reeve/` | 9 | The reeve's asks on a notice board |
| `vermin/` | 10 | Rats at open food and garbage; cats and traps; predators follow thinned herds |
| `seep/` | 11 | Wet stone and seeps that flood tunnels until sealed |
| `heat/` | 12 | Fire and lava read a material heat table (event-driven, config `exile_legends-heat.toml`) |
| `wanderers/` | 13 | One generated wanderer per deep band, with a lair (`/legends wanderers`) |

Pure packages hold the rules with no Minecraft types and have JUnit tests. Build from the repo root:
`./gradlew :exile-legends:build` and `./gradlew :exile-legends:test`. Follow-ups: #171-#173, #175-#177.
