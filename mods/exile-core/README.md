# Exile Core

A NeoForge 21.1 mod for Minecraft 1.21.1, made in Modlab for Minecraft.

- `gradle wrapper` once (or open in IntelliJ IDEA), then `./gradlew runClient` for a dev client.
- `./gradlew build` builds `build/libs/` and copies the jar to `dist/exile_core.jar`.
- Modlab's Install links `dist/exile_core.jar` into the instance's `mods/` folder; Uninstall removes only that link.

## Jev, the judge (server only)

On server start (dedicated or integrated) Exile Core installs Jev, TypeSafe System One, as `ExileServices.judge()`
(`jev/JevSetup`, client in `libs/exile-rules` `judge/`). It needs `TYPESAFE_API_KEY` in the server's environment;
without it the judge is off and the rules decide. The key is never in config, logs or the pack. Tunables (endpoint,
model, timeouts, 50 calls a day, cache) are in `serverconfig/exile_core-server.toml` under `jev`.

## Broken gear (issue #37, partial)

Ordinary items using `ItemStack.hurtAndBreak` retain their stack and a persistent broken marker at the break point;
Tinkers items keep their own behavior. Broken standard item use, attack, harvesting and normal equipment modifiers
are suppressed, and a tooltip identifies the state. With the item in the main hand and a valid vanilla repair material
in the off hand, use an anvil to repair it; Smithing reduces the maximum-durability loss on broken repairs. One
material restores a quarter of maximum durability. This is an initial forge path, not the completed station system:
other skill stations, mod-specific durability and Curios effects, the crack overlay and in-client acceptance remain
in #37. Items without an `isValidRepairItem` material need a data-driven repair definition before they are covered.

## Crafting at Act 0 (issue #20)

`crafting/` (registered by `CraftingRegistry.init`). Your own grid is one cell: the inventory's 2x2 keeps only its
top-left slot (the other three are inactive and drawn as inlaid wood). A log there makes a crafting stump, one block
per wood (`CraftingRegistry.WOODS`; assets and data from `tools/gen_crafting_stumps.py`). The stump is worked in the
world, not in a menu: its 3x3 grid is inlaid on its top (`StumpRenderer`), starting with the 2x2.

- Use an owned cell with an item to lay one on it (sneak: the whole stack); with an empty hand to take it back.
- Sneak-use a bare cell to inlay it with coins (ring 3: 3 of `#exile_core:coins/copper`); it must touch an owned
  cell (`CraftGrid` in `libs/exile-rules`). The cells stay on the item when the stump is broken (`exile_core:craft_cells`).
- Use a side to work the recipe on the grid (sneak with an empty hand: as many as the grid allows); the result floats
  over the grid while it matches. Every craft trains the station's skill (Construction) through `ExileXp`.
- With nothing laid out, using a side opens the recipe-card rack (`RackScreen`, the one menu, for choosing only):
  cards lit when everything is in your inventory or containers within 4 blocks, dimmed when one ingredient short.
  Click lays a set out on the owned cells (`CraftGrid.place`, sliding and mirroring); shift-click as many as you can.

Stations come from `data/<ns>/exile/stations/*.json` (`StationAssignments`): recipe ids (or `prefix*`), output tags
and mods per station, with a default station for the rest. A recipe crafts only at its station; your own grid
(`exile_core:hand`, also any vanilla crafting menu, via `CraftingMenuStationMixin`) makes the recipes named for it
plus any one-ingredient recipe nothing names. The vanilla crafting table no longer opens; it is a part, made on a stump.
