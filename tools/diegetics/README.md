# Diegetics test kit

A data pack with one function per group of hand-worked stations. Each sets creative mode and gives everything that
group needs. The kits marked *builds* also place blocks around you, so stand on open ground. Start with
`/function diegetics:help`: it lists every kit, and clicking a line runs it.

| Command | What it sets up |
|---|---|
| `/function diegetics:help` | The list of kits, each clickable |
| `/function diegetics:survival` | Back to survival with the clock running, to see wear and spent stacks as a player does |
| `/function diegetics:cues` | Plays every cue once (`/exile cues`), with a campfire and the clock stopped at noon |
| `/function diegetics:stump` | Stump, a knife and logs to cut one from, workbench and recipe cards |
| `/function diegetics:knapping` | Knapping, carving and putting a tool together on a stump |
| `/function diegetics:grindstone` | Salvage and arrows on an assembly bench (stump or Tinker Station). The vanilla grindstone and fletching table are cut (#2415); a placed one shows a ghost of the benches |
| `/function diegetics:pottery` | Pinching clay, firing it, the bow drill and casting a mould |
| `/function diegetics:furnaces` | *Builds* a brick kiln and a blast furnace |
| `/function diegetics:forging` | *Builds* a stone, iron and steel anvil, a lit campfire, a lava pit and a water pit to quench in |
| `/function diegetics:guns` | Gun parts, the vise, a sledge hammer and sockets (gems: the Apotheosis creative tab) |
| `/function diegetics:kitchen` | Prep table, pot, board, keg, hide rack and salt pan |
| `/function diegetics:cooks_kitchen` | *Builds* Cooking's station 3 blocks north: the Cook's Table with a stove and pot, oven, campfire, smoking station, ice, prep table, cutting board, keg, cheese cask and a chest of ingredients |
| `/function diegetics:lab` | The chemist's bench and its apparatus (light the campfire touching them) |
| `/function diegetics:alchemy` | Cauldrons, paddle, ladle, bellows and the alchemy bench |
| `/function diegetics:apothecary` | *Builds* Alchemy's station 3 blocks south: the Alchemy bench (its hub), a drying rack, an iron and a clay cauldron over lit campfires, and a chest of reagents and finishers; with the paddle, ladle, bellows, mortar and water |
| `/function diegetics:storage` | Work crates, a stockpile (posts, cordage), gear racks, ammo stores, rod holder, memorial carving |
| `/function diegetics:wiring` | Four wire colours, facades, breaker, heater, a wrench and creative power |
| `/function diegetics:market` | Beads, market stall, Town Ledger and charter, export post, toll post, goods to sell |
| `/function diegetics:critters` | Butterfly nets (any critter) and a brush for gilt |
| `/function diegetics:genomics` | *Builds* a watered plot; the Breeder's Loupe and seeds |
| `/function diegetics:explosives` | *Builds* a target wall 10 east; charges in plain, sticky and bouncy casings |
| `/function diegetics:machines` | *Builds* an ore floor 6 below you; Satiscraftory and Manifold machines |

**One kit per process.** Every diegetic process (every how-to card: a hint with `"tooltip": true`) has its own kit,
`/function diegetics:process/<key>` (`process/list` lists them, clickable). It builds that process in front of you,
turned to the way you face, gives what you need and says in one line what to do first. The kits are written from
[processes.json](processes.json) by `gen_processes.py`; edit the JSON, never the generated functions. A card that is a
moment rather than a process (seen stealing, jailed) is listed under `_situations` with the reason it has no kit.
State a datapack can't set (townsfolk, a sapper at work, a perk, a filled need, a death record, a loot table) comes
from `/exile demo_state <name>` (operators; Exile Core's `demo/DemoStates`, each mod registering its own), called from
the kit's `commands`; a run's state too (the Keeper fallen, the landing below, a ziggurat run with floor 1 cleared),
which acts on the world itself, so use those kits in a test world. What even that can't set stays a yellow `gap` line.
`check.py` fails a new card with neither, and a kit left stale:

```bash
python3 tools/diegetics/gen_processes.py
```

The kits give only items the pack keeps. Cut items (flint and steel, the vanilla furnace, smoker, anvil, grindstone,
fletching table, shears, fishing rod) give way to what replaced them. Check after editing a kit (no unknown or cut
ids, every process card has a kit, process kits up to date):

```bash
python3 tools/diegetics/check.py
```

It stands outside `datapacks/` on purpose: everything there ships to players. Install it in a test instance, then run
`/reload` in the world (a new world picks it up by itself):

```bash
rsync -a --delete tools/diegetics/pack/ "<instance>/moonlight-global-datapacks/diegetics/"
```

`install-instance.sh` mirrors only the packs in `datapacks/`, so it leaves this folder alone. One unknown item drops its
whole function: look for `Failed to load function` in `logs/latest.log`.

A hammer is anything in `#exile_tinkers:forging/hammers`: the sledge hammer, and every hammerstone (loose rocks and
flint) too.

**Trying the two rooms.** `apothecary`: fill each cauldron with a water bucket, then use the bench with an empty hand.
It puffs dust at each part it found and shows the parts it has (or what it still wants). Brew once by hand and bottle
it; from then on the bench's cards list that brew, and a pick brews it in a fresh cauldron of its base, taking the
makings off the chest. Hold a bottled brew at the bench with nothing in your off hand to pick a finish from the chest.
`cooks_kitchen`: use the Cook's Table to stand up the dishes the kitchen can make (bread, cookies, roasts, stews); a
pick cooks it from the chest. Break a part and use the hub again to see what changes.

## Ponder scenes

Ponder is how the pack shows how a thing is done. Every diegetic process card has a scene, written by hand in
`assets/exile_core/ponder/scenes.json`; so does every how-to card for a crafting station (sawhorse, crank saws, stamp
mill, rocker box, spalling stone, mason table, vises, moulds): such a scene names its `card`, and each beat says
that card's sentence in turn, copied in by `gen_ponder.py`, so the scene and the card never disagree. A card scene
names the `skill` it trains. Three more files beside it are written from data, never by hand:

```bash
python3 tools/diegetics/gen_form_ponder.py    # forms.json: every formed frame, built course by course and struck
python3 tools/diegetics/gen_room_ponder.py    # rooms.json: every Commons room type, walled in and furnished
python3 tools/diegetics/gen_skill_ponder.py   # skills.json: every skill something placeable trains, station by station
python3 tools/diegetics/gen_ponder.py --lang /tmp/ponder_lang.json   # schematics for all three, and their lang lines
python3 tools/diegetics/gen_ponder.py --check
```

A frame with a how-to card ("formed:..." match) goes on to tell the card after it is struck. A new multiblock, room
type, card scene or process gets its scenes by rerunning the generators (skills last: it reads the others).
`gen_skill_ponder.py --untold` lists the skills nothing placeable trains yet.

The journal plays them: a ▶ beside a process (Processes), a skill (its page), a room (Home), a machine (Works) and
on a recipe kind's stations (Recipes) opens that scene first (`ledger/client/WatchMark`, `HowToKey`). A room need no block can show (a new work
fragment or furniture category) is printed as "left out": add it to `WORK`, `TRAITS` or `PREFER` in
`gen_room_ponder.py`. The rooms whose needs live in Java (`RoomTypeNeeds`) are mirrored in its `ENUM_ROOMS`.

A block that draws only what it holds (a carving, a knapping surface, a clay blank, a forge workpiece, a wire bundle)
implements `hints/ScenePose`: each beat hands it the scene's held item and it takes the look that use gives it in play,
so it never stands empty. Each beat also shows the station's floating verb mark (ADD, FUEL, WORK, TAKE, WAIT, with
what goes in) beside the block (`compat/ponder/SceneTells`): a beat's own `"tell"` (or `"none"`), else the process's
`lit` steps, else a left click with a tool is WORK and a right click on a block already standing is ADD.
On the block's other side the scene shows its dial and, under it, its sneak-look slip (`compat/ponder/SceneReadings`):
a beat's own `"dial": {"gauge": "heat", "share": 0.6}` and `"slip": [{"icon": "<item>", "value": "<figure>"}]`, else
what the posed block itself reads as a `Tell`, else a WAIT beat turns a progress dial and a FUEL beat fills a fuel dial.
Scenes play the Cue kit as the world does (`compat/ponder/SceneCues`, drawn by `CueRenderer.draw`): a beat's
`"cues": [{"cue": "want|no|mark|show|glance|done|made|took|stirred|burst", "items": [...], "why", "gauge", "share",
"particle", "at"}]`, and on every scene a set-in step is taken with a knock, a stroke knocks dust, a refusal is the dust
and the named why-mark, and the last step finishes with the motes and what the process makes popping up.
