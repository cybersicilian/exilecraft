# Exile Lens (dev only)

Flies a camera tour of a fresh world and saves screenshots, so world generation is judged by eye before it ships
(`docs/worldgen.md`, "How we look at it"). Never part of the pack. Its runtime classpath carries the world generation
stack pinned in `pack/mods/` (from Modrinth's Maven) and its jar carries `datapacks/exile-ores` and
`datapacks/exile-world`, so a dev world here is the pack's world.

- Unattended: `../../gradlew runClient -PlensTour=survey -PlensSeed=2027`. It makes a creative, peaceful world from
  the title screen, runs `tours/survey.json`, writes `run/screenshots/lens-survey-*.png` and
  `run/screenshots/lens-survey.txt` (file, position and biome per shot), then quits. Needs a graphical session.
- Another world preset: `-PlensPreset=minecraft:flat` (or `minecraft:amplified`, any preset id; `LensWorld`). The world needs
  Exile Wilderness's last jar (`:exile-wilderness:jar`): the world packs name its structure placement.
- Our own mods load with `-PlensMods=exile-core[,…]` (from their last `jar` builds); `tours/doors.json` shoots Exile Core's swinging doors this way.
- The whole pack: `-PlensPack=<dir>` runs the client in `<dir>` (its `mods/` holds the pack's client jars, e.g. from `pack-run/client/mods`) instead of the world generation stack; `-PlensXmx=8G` sets the heap and `-PlensGc=<file>` writes a GC log. `tours/memory.json` is the memory budget run (`docs/memory-budget.md`). Add `-PlensMods=exile-compat` (with Core and the rest as needed): `pack-run/client/mods` holds no jars of ours, and without Exile Compat Sable and Immersive Portals crash the client at load (#637). Seamless Loading Screen cannot load in a dev client (its mixin has no refmap), so the run moves `<dir>/mods/seamless-loading-screen*.jar` to `<dir>/mods-dev-aside/` and puts it back when the client closes; `-PlensJars` leaves it out too (#1588).
- In game: `/lens tour <name>` runs any tour in `tours/`; `/lens shot` takes one screenshot.
- With the Foundry: `-PlensWithFoundry` adds Exile Frontier (with Core and Commons, from the root build) and Immersive
  Portals, so tours can visit the Sunken Foundry. `tours/descent.json` opens the Descent and rides the drop into the
  Nether and the Ascent back (`../../gradlew runClient -PlensWithFoundry -PlensTour=descent`).
  `tours/wake-stair.json` shoots the Wake Hall's stair to the surface on superflat
  (`-PlensWithFoundry -PlensPreset=minecraft:flat -PlensTour=wake-stair`).
- Tour commands also take `@use <dx> <dy> <dz>`: right-click the block that far from the player's feet (gates,
  doors, hatches), besides `@ground` and `@biome`.
- A tour: `setup` commands, then `stops` (each with `commands`, optional `wait_ticks` and optional `"settle": false`, which shoots without waiting for the terrain to stop loading, for something caught mid-motion), and an optional `survey`
  block (`radii`, `per_ring`, `height_above`, `pitch`) that expands into stops on rings around (0, 0).
- Steps beyond server commands: `@recipes kind <id>`, `@recipes recipe <id>`, `@recipes catalogue [words]` and
  `@recipes plan` open those pages of the Ledger (with Exile Core; an unknown id is logged), and `@close` closes any screen.
- Recipe pages: `tours/recipes.json` shoots every Exile recipe page. Lens's own client has no Tinkers, so run it in
  Tinkers' client, which loads Core, Tinkers and JEI and adds Lens when `-PlensTour` is set: `caffeinate -d ./gradlew :exile-tinkers:runClient -PlensTour=recipes`
  (shots in `mods/exile-tinkers/run/screenshots/`). `caffeinate -d` keeps the display awake: with no display GLFW
  fails with "Failed to locate a primary monitor".
