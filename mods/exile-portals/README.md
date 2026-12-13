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
| Far box: tickets, one-time section send, block deltas | `far/` (`BoxPlan`, `FarViewers`), `mixin/ServerLevelMixin` |
| Crossing: eyes through the plane, speed and heading turned | `cross/Crossings` |
| Messages (server to client) | `net/Payloads` |
| Client: far box, per-section mesh, stencil draw, loading-screen skip | `client/` |
| Iris: its pipelines kept across a crossing, the far world's compiled when its window opens (#1611) | `client/IrisPipelines`, `mixin/IrisPipelineManagerMixin` |
| GameTests | `test/PortalsGameTest` |

**Constraints that keep it cheap.** Windows are static, axis-aligned rectangles up to 8 x 8 with a far end and a Turn
(NONE, FLIP, YAW_*); no moving portals, no local scaling. The far side is a box of sections (48 blocks deep, 24 wider
than the window), ticketed only while a player is within 64 blocks, sent once, then deltas. One stencil pass per window,
two windows a frame, nearest first; no recursion (the far box holds blocks only). No raycast or entity-tracking hooks,
no Sable patches. Items and mobs cross by plain teleport; `interactable` is not honoured (far blocks are seen, never used).

**Known limits** (issues in HANDOFF.md): under a shader pack the window is a flat glow, not the far image (#1601);
sounds do not carry across a crossing; far light is sent once, not updated on deltas; a cells (pool) window's way back
is a plain rectangle.
