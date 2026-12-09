# Surfaces (#38)

No menus: every interface is a panel set into the world. Status 2026-12-09: the pure core exists; nothing renders or is migrated yet.

**Core** (`libs/exile-rules/.../rules/surface/`, pure Java, unit-tested): `Panel` (pixel grid laid on a face rectangle, `pick` ray-picks the pressable under a view ray, `REACH` bounds it so the server can re-run the same pick), `Widget` (Gauge, Tank, Slot, Button, Dial, Text; pressables carry the server action id), `Style` (chalk and parchment Acts 0-2, mechanical 3-5, amber 6-9; a Reach builds its own `Style`).

**Next, in Exile Core:** (1) a `SurfaceRenderer` block entity renderer that draws a `Panel` on a face using the `Style`; (2) a client pick on use-click sending a `SurfacePress(pos, face, action)` payload, which the server validates by re-picking from the player's eye within `REACH`; (3) first-person held-item panels; (4) migrate one machine and one station (done when both work entirely through surfaces in a dev world), then the rest of the bible's table.

Open calls for Ian: player inventory, text entry, EMI browsing, deep AE2/Tinkers/Apotheosis screens.

## UI kit status (#32, checked 2026-12-09)

The GUI base exists: `ui/client/dusk/Dusk` (palette) and `DuskArt` (`panel`, `slot`, `box`, `rule`, `bar`), with `KitButton`, `MachinePanelScreen`/`MachineKit`, `TrialScreen` tabs (`SkillsTab`, `PerksTab`), the Jade `dusk.json` theme and exile-compat's `KitTabsMixin` (a third-party screen, Minetorio) on it.
- Done by that check: Exile Core's skill screen, one third-party screen.
- Not done: the crafting menu. `CraftingMenuStationMixin` only gates stations; no screen skin draws vanilla's crafting table in `DuskArt`. Also no shared resource pack exists yet (`pack/resourcepacks/` holds only `fluid-foolish.pw.toml`), so panel/slot/button textures for screens we can't mixin are unshipped, and the one UI sound set is not built.
- Next: a client mixin on `CraftingScreen` background/slots using `DuskArt.panel`/`slot`; then a `pack/resourcepacks/exile-ui` pack for the textures and sounds. Written, not compiled or booted.
