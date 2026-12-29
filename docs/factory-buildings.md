# Factory buildings

A building bigger on the inside, after Factorissimo 2 (Ian, 2026-11-29). You build a small shell in the world; its
doorway is a see-through Immersive Portals doorway into a much larger room in the factory dimension. Ports in the
shell pass items, fluids and power between the two sides, and everything stored in the room counts as stored at the
building.

## How it plays

1. Build the **factory hall** (`data/exile_core/exile/multiblocks/factory_hall.json`): a 7 by 7 shell five blocks
   high (a floor, three wall rows, a roof) of factory shell blocks (`#exile_core:factory_shell`: bricks, stone and
   deepslate bricks, mud and blackstone bricks, Create's andesite, brass and copper casings, industrial iron). Leave a
   doorway two high in the middle of the front wall and set the **factory controller** beside it. Build it facing any
   way. The inside of the shell is never used.
2. When it forms, the controller takes a plot in `exile_core:factory` and builds a **32 by 12 by 32 room** there,
   walled with unbreakable factory wall, its door in the middle of the south wall.
3. The building's doorway opens onto the room's door, both ways, as a see-through portal: look in and you see the
   room; walk in and you are inside, the door behind you. Without a portal mod, use the controller to go in and walk
   into the room's door to come out.
4. Any wall or roof block of the shell may be a **factory port** instead. Each pairs with a port in the same face of
   the room, at the same relative place (a port in the middle of the east wall lands in the middle of the room's east
   wall). A port has one role from the shell rule (#449): items in, items out, fluids in, fluids out, or power. Turn it
   with a wrench; its twin follows. A pipe, belt or funnel on one side reaches whatever touches the twin on the other,
   only the way the role says.

   **First transfer.** Put an item input port in the lowest row of the right wall. Against its outside
   face set an Oak Chest with one stick. In the other room, fit an Andesite Funnel to the matching
   port with the arrow pointing into the room. Collect the stick. If nothing moves, check the arrow
   with a wrench and look for a gap behind the outside chest. The port has no storage of its own.
   The chest accepts sticks and refuses placeable blocks.

5. The room's storage (stockpiles, chests, drawers, anything `StockpileAccess` reads) counts as **stored at the
   controller**: crafting from nearby, the nearby storage panel and towns see it, and an AE2 storage bus or a Create
   funnel on the controller reaches all of it at once.
6. Break the controller and it keeps its plot: build the hall again anywhere and the same room is behind the door.

## Rules it keeps

- **Not a chunk loader.** The room is loaded while the building is and sleeps when it does.
- **Hides no pollution.** The room's air vents out of the building's chunk every 10 seconds.
- **One size** (rule 2). A bigger room alone is a number. The room's size is data (`properties.factory.interior`), so
  a later building with its own verb may pick another.
- **Nesting works**, as in Factorissimo; a factory standing inside its own room, however deep, stays shut.
- **Act 9, Prometheum** by its role (non-locality). Iron for the housing and door, brass for the port's mechanism.
  Ian kept Act 9 (29 Nov 2026, #715). GameTests: #714.
- **Art** (#713, `tools/textures/factory.py`): items pass a square grated hatch, fluids a round flanged socket, power a
  copper terminal; 'in' ports carry four brass chevrons pointing inward, 'out' ports outward, on every face. The
  controller's Prometheum window is dark until the hall forms. The room's wall is riveted iron panels.

## Where the code is

| Piece | Where |
| --- | --- |
| Pure geometry: plots, the room's door, port mapping, the doorway's turn | `libs/exile-rules/.../rules/factory/FactoryLayout.java`, tested in `FactoryLayoutTest` |
| Controller, ports, room, doorway, tickets, plots | `mods/exile-core/.../multiblock/factory/` (`FactoryRegistry` starts it) |
| The room's storage as stored here | `storage/RemoteStore` (read by `StockpileService`), `storage/BoxItemHandler` (any box as one item handler) |
| Quarter-turn doorways | `compat/portals/SeeThroughPortals.Turn.YAW_*`, mapped in `ImmersivePortalsBridge` |
| The dimension | `data/exile_core/dimension/factory.json`, `dimension_type/factory.json` (void, no skylight, ambient light 0.5) |
| Ledger | `docs/progression/ledger/storage.csv` (`exile_core:factory_*`) |

## Reuse

`RemoteStore` and `BoxItemHandler` are general: any block whose storage lives elsewhere (a later ender chest, a
cart's cargo bed seen from its depot) can present it through `StockpileAccess` the same way, and any box of a level
can be handed to item logistics as one handler. `SeeThroughPortals.Turn.yaw` serves any doorway between walls that
face different ways. `FactoryLayout` has no Minecraft types.

## Not yet checked in game

Boot tests are paused (#632); #712 is the check-list for that boot: the
doorway's turn, ports with Create, Oritech and AE2, the storage bus on the controller, venting, nesting, rebuild.
The Lens tour `portals` (`mods/exile-lens/tours/portals.json`) ends with `factory-*` stops: a south-facing hall
built at x=400, shot into its doorway, and the room (plot 0) shot from inside, looking back out through its door.

## Design calls

Defaults already applied; change one by editing the storage ledger rows and the recipe.

1. **When factories open.** A room bigger than its building is spatial folding, and the role table gives that verb to
   Prometheum (non-locality, with AE2's spatial IO and quantum ring). **Applied: Act 9**, the controller made of iron,
   brass, an iron door and Prometheum at the engineering bench (Engineering 65), ports of iron, brass and a hopper.
   **Decided (Ian, 29 Nov 2026): keep Act 9** (#715). Act 7 (with AE2 and the FE network) and Act 4 (steel, to
   organise a Create base) were offered and not taken. In-game checks: #712.
2. **One size.** Rule 2 (verbs, not numbers): the pack ships one building, the 7 by 7 hall over a 32 by 12 by 32 room.
   A bigger room alone would be a stat tier, so there are no small, medium and large factories. A room's size is data
   in its definition (`properties.factory.interior`), so a later building with its own verb can choose another.
   Nesting a factory inside a factory works, as in Factorissimo; a factory inside its own room stays shut.
3. **The room hides nothing.** Its air pollution vents out of the building's own chunk every 10 seconds; it is loaded
   only while the building is (not a chunk loader); its storage counts as stored at the controller, so towns and
   crafting from nearby see it. Applied.
4. **Ports keep the shell rule's roles.** A port passes one thing one way (items in or out, fluids in or out) or power
   either way, turned with a wrench, so routing stays the player's design (#449). Power crosses as FE on the one
   network; Create rotation does not pass (a room that wants shafts makes its own rotation inside, from FE or steam).
   Applied.
