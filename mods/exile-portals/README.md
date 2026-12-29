# Exile Portals

See-through portals for the Exilecraft pack (NeoForge 21.1, Minecraft 1.21.1), built for #1572 on the spike's findings
(#1571, `mods/exile-portals-spike`). Design: `docs/globe.md` § Exile Portals. It is the implementation behind Exile
Core's `compat/portals/SeeThroughPortals` (`SeeThroughPortals.register` at mod load); every caller keeps its plain
teleport when this mod is absent.

**Status: written, never compiled or booted** (no-build rule, 2026-12-05). The first build and the GameTests are the
next step.

| Part | Where |
|---|---|
| Window model, turn math, save data | `window/` (`Window`, `TurnMath`, `Windows`) |
| Far box: tickets, one-time section send, block deltas, light resent after them | `far/` (`BoxPlan`, `FarViewers`), `mixin/ServerLevelMixin` |
| Crossing: eyes through the plane, speed and heading turned | `cross/Crossings` |
| Messages (server to client) | `net/Payloads` |
| Client: far box, per-section mesh, stencil draw, loading-screen skip | `client/` |
| Iris: its pipelines kept across a crossing, the far world's compiled when its window opens (#1611) | `client/IrisPipelines`, `mixin/IrisPipelineManagerMixin` |
| GameTests | `test/PortalsGameTest` |

**Checking a locked window.** Stand two Survival players beside a converted Twilight pool. Give just one the
Keeper advancement. Only that player should see the far blocks and light changes. Looking at the pool should
stay quiet. Crossing while locked should give the usual refusal cue. Withdraw the advancement and check that
the view closes before the next change. Check an ordinary doorway alongside it. The Descent shows the shaft
from below, with travel back through the separate ascent door.

**Constraints that keep it cheap.** Windows are static, axis-aligned rectangles up to 8 x 8 with a far end and a Turn
(NONE, FLIP, YAW_*); no moving portals, no local scaling. The far side is a box of sections (48 blocks deep, 24 wider
than the window), ticketed only while a player is within 64 blocks, sent once, then deltas. One stencil pass per window,
two windows a frame, nearest first; no recursion (the far box holds blocks only). No raycast or entity-tracking hooks,
no Sable patches. Items and mobs cross by plain teleport; `interactable` is not honoured (far blocks are seen, never used).

**Follow-ups written** (#2993, not compiled or booted either):

- **Sounds carry across a crossing.** `Minecraft.setLevel` stops every sound; for a window crossing only the sounds
  tied to a spot in the world left behind stop (blocks, creatures, weather, jukeboxes), and music, ambience, voices
  and the player's own sounds play on (`mixin/MinecraftSoundCarryMixin`, `ClientCrossing.leaveBehind`).
- **Far light follows block changes.** A change in or beside the far box that gives off or blocks light has the light
  of its section and the sections round it sent again four ticks later (`FarViewers.relight`, `Payloads.Light`), and
  the client remeshes them. A window stays drawn while sections remesh (`FarMesh.shown`).
- **A pool's way back is the pool.** `Window.reverse` carries the cells to the far end (`farCells`); a far end that
  is off the block grid keeps the bounding rectangle.

**Known limits:** under Exile Lantern the far side is drawn through the stencil and lit by the far world's rules
(#1601); under any other shader pack the window is a flat glow, not the far image (an unshaded far image composited
after the pack is not built). Sounds at a place (a far waterfall) are not heard through a window, only after
crossing.
