# Surfaces (#38)

No menus: every interface is a panel set into the world. Status 2026-12-09: built as plates, boards and cues (below); the old pure surface core is gone (#3008).

**Superseded for machines and stations (Ian's cards, 2026-12-06).** #38's goal "one machine and one station work entirely through surfaces" was replaced by [docs/multiblock-look-and-panels.md](multiblock-look-and-panels.md): every machine and station has a plate in the world for the glance (gauges seen by everyone near, `ui/client/machine/MachinePlate`, `HostPlateRenderer`) and a Dusk panel for its controls (`MachinePanelScreen`), #2552 and #2556. Hand verbs stay on the machine's parts. The other in-world halves are built too: the pick-boards (`WorldBoard`: card rack, tally board, #1737), the cue kit's dials and process cards, and CelesTech's monitors as the Act 8-9 style (#705).

**The surface core was removed (#3008, 2026-12-09).** `libs/exile-rules/.../rules/surface/` (`Panel`, `Widget`, `Style`, `PanelTest`; e719a732) was never called. Its act styles (chalk, parchment, mechanical, amber by act) did not match the four-era plate look Ian chose (`MachinePlate.Look` by `MachinePanel.Era`: Hearth, Mill, Foundry, Star), and `WorldBoard` picks rows with the crosshair through `BoardRelay`, so no named system needed its widgets or ray pick. It is in git history if a face with pressable widgets (re-picked on the server within reach) or a held-item panel is wanted where a Dusk panel won't do.

Settled calls: the player inventory, typing, the Ledger (the recipe viewer since EMI left, #1758) and deep AE2/Tinkers/Apotheosis screens stay screens, restyled to the Dusk kit (#32).

## UI kit status (#32, checked 2026-12-09)

The GUI base exists: `ui/client/dusk/Dusk` (palette) and `DuskArt` (`panel`, `slot`, `box`, `rule`, `bar`), with `KitButton`, `MachinePanelScreen`/`MachineKit`, `TrialScreen` tabs (`SkillsTab`, `PerksTab`), the Jade `dusk.json` theme and exile-compat's `KitTabsMixin` (a third-party screen, Minetorio) on it.
- Done by that check: Exile Core's skill screen, one third-party screen.
- Not done: the crafting menu. `CraftingMenuStationMixin` only gates stations; no screen skin draws vanilla's crafting table in `DuskArt`. Also no shared resource pack exists yet (`pack/resourcepacks/` holds only `fluid-foolish.pw.toml`), so panel/slot/button textures for screens we can't mixin are unshipped, and the one UI sound set is not built.
- Next: a client mixin on `CraftingScreen` background/slots using `DuskArt.panel`/`slot`; then a `pack/resourcepacks/exile-ui` pack for the textures and sounds. Written, not compiled or booted.

## Per-era style extension point (#705, 2026-12-17)

`PlateStyle` / `PlateStyles.register(Era, style)` (`ui/client/machine/`) lets an add-on replace how an era's plate is drawn; `MachinePlate.draw` asks it first and falls back to Core's look when none is registered or it returns false. Core knows no add-on. **Left:** the CelesTech fork's thin adapter registering `MonitorEnVivo`/`PantallaEnMonitor` for `Era.STAR` (private repo, not here); clicks on the monitor (plates are glance-only, so click input needs a hit-test hook, not built); Oritech Act 8 machines in `mods/oritech` declaring plates. Written, not compiled or booted.
