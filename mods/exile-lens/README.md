# Exile Lens (dev only)

Flies a camera tour of a fresh world and saves screenshots, so world generation is judged by eye before it ships
(`docs/worldgen.md`, "How we look at it"). Never part of the pack. Its runtime classpath carries the world generation
stack pinned in `pack/mods/` (from Modrinth's Maven) and its jar carries `datapacks/exile-ores` and
`datapacks/exile-world`, so a dev world here is the pack's world.

- Unattended: `../../gradlew runClient -PlensTour=survey -PlensSeed=2027`. It makes a creative, peaceful world from
  the title screen, runs `tours/survey.json`, writes `run/screenshots/lens-survey-*.png` and
  `run/screenshots/lens-survey.txt` (file, position and biome per shot), then quits. Needs a graphical session.
- Our own mods load with `-PlensMods=exile-core[,…]` (from their last `jar` builds); `tours/doors.json` shoots Exile Core's swinging doors this way.
- The whole pack: `-PlensPack=<dir>` runs the client in `<dir>` (its `mods/` holds the pack's client jars, e.g. from `pack-run/client/mods`) instead of the world generation stack; `-PlensXmx=8G` sets the heap and `-PlensGc=<file>` writes a GC log. `tours/memory.json` is the memory budget run (`docs/memory-budget.md`). Add `-PlensMods=exile-compat` (with Core and the rest as needed): `pack-run/client/mods` holds no jars of ours, and without Exile Compat Sable and Immersive Portals crash the client at load (#637).
- In game: `/lens tour <name>` runs any tour in `tours/`; `/lens shot` takes one screenshot.
- With the Foundry: `-PlensWithFoundry` adds Exile Frontier (with Core and Commons, from this composite) and Immersive
  Portals, so tours can visit the Sunken Foundry. `tours/descent.json` opens the Descent and rides the drop into the
  Nether and the Ascent back (`../../gradlew runClient -PlensWithFoundry -PlensTour=descent`).
- Tour commands also take `@use <dx> <dy> <dz>`: right-click the block that far from the player's feet (gates,
  doors, hatches), besides `@ground` and `@biome`.
- A tour: `setup` commands, then `stops` (each with `commands`, optional `wait_ticks` and optional `"settle": false`, which shoots without waiting for the terrain to stop loading, for something caught mid-motion), and an optional `survey`
  block (`radii`, `per_ring`, `height_above`, `pitch`) that expands into stops on rings around (0, 0).
- Steps beyond server commands: `@emi category <id>` and `@emi recipe <id>` open that EMI page (when EMI is
  loaded; an unknown id is logged as a warning), and `@close` closes any screen.
- Recipe pages: `tours/emi.json` shoots every Exile EMI page. Lens's own client has no Tinkers, so run it in
  Tinkers' client, which loads Core, Tinkers and EMI and adds Lens when `-PlensTour` is set: `caffeinate -d ./gradlew :exile-tinkers:runClient -PlensTour=emi`
  (shots in `mods/exile-tinkers/run/screenshots/`). `caffeinate -d` keeps the display awake: with no display GLFW
  fails with "Failed to locate a primary monitor". Set `dev-mode: false` in that run's `config/emi.css`, or EMI's
  untranslated-tag warnings cover the pages.
