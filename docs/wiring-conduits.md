# Energy wires (Ender IO conduits)

Ian, 2026-11-29: Ender IO is the pack's **energy conduit**, and a tile must hold the **four wire colours** (red, blue,
green, yellow). Items, fluids and gases stay on Create (pipes, belts, funnels). Signal wiring (Terraria-style
triggers, gates and actuators) stays Exile Core's own plan in #22; Ender IO's redstone conduit is not used.

## What a player gets

| Thing | Act | Made | Notes |
| --- | --- | --- | --- |
| Red, Blue, Green, Yellow Energy Wire | 3 | 5 conduit binder, 2 copper wire, 1 dye, 1 bronze plate → 8 (Engineering 15) | Each colour is its own FE network. All four share one block and never join. 10,000 FE/t per wire (20 MW) |
| Conduit Binder | 3 | gravel, sand and clay, fired in a furnace | Only wires and facades use it |
| Conduit Facade, Transparent Facade | 3 | binder (and clear glass) | Hide wires inside a wall |
| Hardened facades | 4 | add obsidian dust | Blast-proof |
| Painting a facade | 3 | one facade and any block at the bench; the block comes back | `exile_core:paint_facade`, in place of Ender IO's Painting Machine |
| Seeing wires behind facades | 0 | hold Create's wrench, or wear goggles (the wiring lens) | Create's wrench also configures and removes wires (Ender IO accepts any `#c:tools/wrench`). Worn: anything Create counts as goggles (#408) |

Wires connect to any block that holds FE (Crafts & Additions, the Oritech fork, AE2's energy acceptor and,
once built, Exile Core's power cells). They replace Oritech's energy pipe, which is cut (#407): its charger and reactor
energy port take any colour of wire. Oritech's superconductor is a crafting part only (late-tech call 9, Ian
2026-11-30): power travels past Act 7 as a laser beam, its own grid (`docs/progression/design-calls-laser-power.md`). Right-clicking a connection with the wrench opens Ender IO's energy screen (insert, extract, redstone
control, priority). Energy text reads in J and W (`libs/exile-rules` `units/EnergyUnits`, 1 FE = 100 J,
1 FE/t = 2000 W).

## How it is built

- **Four conduit types** (`mods/exile-core/.../compat/enderio/`): an Ender IO bundle holds at most one conduit of each
  type, so four colours in one tile need four types. `EnergyWires` registers `exile_core:{red,blue,green,yellow}_wire`
  in Ender IO's conduit type registry, built like Ender IO's own energy type. `EnergyWire` is the conduit: Ender IO's
  energy network, path speed limit and connection config, plus a colour that only joins itself.
  `EnergyWireStorage` is the block-side FE handler (Ender IO's logic, reading the node's own wire). The bundle hands a
  neighbour the first conduit's capability, so a wire answers only on a side where it is wired to a block in extract
  mode. Otherwise one colour would shadow another.
- **Data**: `data/exile_core/enderio/conduit/<c>_wire.json` (texture, name, rate, all data), recipes in
  `data/exile_core/recipe/wiring/`, Engineering build XP in `exile/machine_xp/enderio.json`. All are conditional on
  Ender IO being loaded. Textures are drawn by `tools/textures/wire_conduits.py` (our design on Ender IO's 64x64
  layout).
- **The rest of Ender IO is cut** (`docs/progression/ledger/wiring.csv`, generator
  `tools/progression/generators/wiring/wiring_gen.py INDEX_DIR`):
  - 1,240 of its 1,249 recipes are removed, keeping only the binder and facades.
  - 36 Oritech `compat/enderio` recipes are removed.
  - Its three global loot modifiers never fire.
  - Its two Curios charm slots are not given to players.
  - Create's wrench is added to `#enderio:enderio/hide_facades`.
  - EMI: `enderio:conduit` is one item with a component per kind, so the hidden-items tag can't hide the cut kinds.
    `assets/exile_core/emi/index/stacks/cut_conduits.json` removes Ender IO's own conduit stacks (energy tiers, item,
    fluid, redstone, ME) from EMI's index by component, leaving the four wires.
  - Ender IO's built-in data packs (`farming_station`, `enderface`, `niard`) are feature packs, off by default: the
    boot-test world lists all three under `DataPacks.Disabled` (checked 2026-11-29). Nothing to do unless a world
    turns them on.
- **Worn reveal** (`mixin/compat/enderio/client/FacadeRevealMixin`, `compat/enderio/WornReveal`): Ender IO shows
  wires only for a held `#enderio:enderio/hide_facades` item; the mixin also shows them while the player wears what
  Create's `GogglesItem.isWearingGoggles` counts (Create goggles, a helmet with goggles smithed on, and the Exile
  Tinkers goggles modifier once it registers a predicate, #6). Create is reached by reflection.
- **Dependency**: Exile Core compiles against Ender IO 8.2.14-beta (`build.gradle`, compileOnly). The dev run loads it
  only with `-PwithEnderIO`, because without the pack's data pack all of Ender IO's machines are live and skew the
  congruency audit.

## Checked

- `libs/exile-rules` `WiringRulesTest` (colours, J/W) passes.
- With `runGameTestServer -PwithEnderIO`, `EnergyWireGameTest` passes: four colours fit in one tile and a second red
  does not, colours never join, and the facade paint recipe works and returns the block.
- A clone of the pack's boot server with Ender IO, this Exile Core build and the repo's data packs reached Done in 33 s
  with no Ender IO, Exile Core or Oritech parse errors (2026-11-29).

## Not yet checked (needs a client)

Placing and wiring in a world, energy actually flowing generator to machine on one colour only, the textures,
facades in a wall, the wrench reveal, the tooltip. See the issue linked from HANDOFF.md.

## Extension points

- More colours or a later tier: add a `WireColour` (libs/exile-rules) or a second conduit JSON per colour with a higher
  `transfer_rate`. Ender IO lets a faster conduit of the same type replace a slower one in place, but rule 2 asks for a
  new verb, not a number.
- The signal wiring (#22) reuses `WireColour`.
