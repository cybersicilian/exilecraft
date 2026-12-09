# Surfaces (#38)

No menus: every interface is a panel set into the world. Status 2026-12-09: the pure core exists and is unused; the machine and station half was built another way (below).

**Core** (`libs/exile-rules/.../rules/surface/`, pure Java, unit-tested): `Panel` (pixel grid laid on a face rectangle, `pick` ray-picks the pressable under a view ray, `REACH` bounds it so the server can re-run the same pick), `Widget` (Gauge, Tank, Slot, Button, Dial, Text; pressables carry the server action id), `Style` (chalk and parchment Acts 0-2, mechanical 3-5, amber 6-9; a Reach builds its own `Style`).

**Superseded for machines and stations (Ian's cards, 2026-12-06).** #38's goal "one machine and one station work entirely through surfaces" was replaced by [docs/multiblock-look-and-panels.md](multiblock-look-and-panels.md): every machine and station has a plate in the world for the glance (gauges seen by everyone near, `ui/client/machine/MachinePlate`, `HostPlateRenderer`) and a Dusk panel for its controls (`MachinePanelScreen`), #2552 and #2556. Hand verbs stay on the machine's parts. The other in-world halves are built too: the pick-boards (`WorldBoard`: card rack, tally board, #1737), the cue kit's dials and process cards, and CelesTech's monitors as the Act 8-9 style (#705).

**What is left of the core:** nothing calls `rules/surface` yet; the plate draws its own era look (`MachinePlate.Look`). Either the plate (and the boards) draw through `Panel`/`Style`, or the core goes. Pressable widgets on a face (`SurfacePress` re-picked on the server within `REACH`) and held-item panels are wanted only where a Dusk panel would not do.

Settled calls: the player inventory, typing, the Ledger (the recipe viewer since EMI left, #1758) and deep AE2/Tinkers/Apotheosis screens stay screens, restyled to the Dusk kit (#32).

## UI kit status (#32, checked 2026-12-09)

The GUI base exists: `ui/client/dusk/Dusk` (palette) and `DuskArt` (`panel`, `slot`, `box`, `rule`, `bar`), with `KitButton`, `MachinePanelScreen`/`MachineKit`, `TrialScreen` tabs (`SkillsTab`, `PerksTab`), the Jade `dusk.json` theme and exile-compat's `KitTabsMixin` (a third-party screen, Minetorio) on it.
- Done by that check: Exile Core's skill screen, one third-party screen.
- Not done: the crafting menu. `CraftingMenuStationMixin` only gates stations; no screen skin draws vanilla's crafting table in `DuskArt`. Also no shared resource pack exists yet (`pack/resourcepacks/` holds only `fluid-foolish.pw.toml`), so panel/slot/button textures for screens we can't mixin are unshipped, and the one UI sound set is not built.
- Next: a client mixin on `CraftingScreen` background/slots using `DuskArt.panel`/`slot`; then a `pack/resourcepacks/exile-ui` pack for the textures and sounds. Written, not compiled or booted.
