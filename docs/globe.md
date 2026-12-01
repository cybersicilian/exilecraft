# The layered globe

Ian, 2026-12-01: "the core of the overworld is the undergarden, and the core of that is the nether - and going down
gets you into those lower dimensions - and then can spit you out on the other side. We'll also need a small "core"
dimension where we'll put the end game content. The sunken foundry should descend you into the undergarden, and its
antipode should rise accordingly - these should be the only two ingress / egress points from the nether /
undergarden." The doors between layers are see-through, on a portal mod of our own (§ Exile Portals).

Status: **planned**, epic #1570. Ian's calls are in § Calls; everything else is a default (README rule 10).

## The layers

The land's disc (10,000 round the Foundry, `docs/worldgen.md`) reads as a sphere map with the Foundry at the north
pole, measured as true distance from it. Every layer below is a smaller sphere round the same centre, mapped the same
way, so a dimension's portal scale is the ratio of its sphere to the crust's. The scales the pack already uses for the
Undergarden and the Nether are exactly the ones nested shells would give.

| Layer | Dimension | Scale | Disc radius | Sphere radius (fiction) | Acts |
|---|---|---|---|---|---|
| Crust | overworld | 1:1 | 10,000 (land) | 3,183 | 0 to 9 |
| Mantle | the Undergarden | 1:4 | 2,500 | 796 | 4 (catacombs 5) |
| Outer core | the Nether | 1:8 | 1,250 | 398 | 4 to 5 |
| Inner core | **the Core** (new) | 1:16 | 625 | 199 | 10 |

Earth's order fits: a liquid outer core (the Nether's lava seas) round a solid inner core. The acts don't change.
The Undergarden was already Act 4 and the Nether Acts 4 to 5, so putting the Undergarden first moves no ledger rows.

**Topology.** The Boundary Seas wrap the overworld like a Civilization map: sail east and come back from the west on
the same line. That makes the overworld a torus, not a sphere, and that's fine for play. The globe lives in the
polar axis and the scales. The lower layers are plain discs with the edge wind and no wrap: wrapping a disc's rim to
its opposite side turns it into a projective plane, and everything that crosses comes back mirrored.

## The poles

The only ways between the overworld and the underground are the two poles.

- **North: the Descent** (Exile Frontier). The Foundry's floor opens onto the **Undergarden**, not the Nether, at
  Undergarden (0, y, 0), with the Ascent gate beside the landing. The Nether is reached only by going down through
  the Undergarden's floor. Undergarden portal frames never light, as Nether frames already don't
  (`NetherPortalLockout`).
- **South: the Rising.** The Foundry sits at the centre, so its antipode is the whole rim of the disc. A sphere's
  south pole is one point, but on the map it is the full circle. The south pole is set **due south** (+z) on
  every layer's rim:
  - In the overworld at (0, 10,000), where the land's circle is always sea and the Boundary Seas are narrowest. The
    Rising stands there as a sea stack.
  - In the lower layers, a mouth 16 blocks inside each rim: Undergarden (0, 2,484), Nether (0, 1,234),
    Core (0, 609).

  Each mouth leads up to the next layer's mouth (Ian's call 3), so an Act 4 player can cross 2,500 blocks of
  Undergarden and come up in the Outlands. The only thing stopping them is danger.
  - *Default:* the stack's hatch opens from below first. Once someone has come up through it, it works both ways.
    That keeps the Foundry Keeper as the only first way down.

## Going down

- **Through a floor.** The Undergarden's floor opens onto the Nether's roof, and the Nether's floor onto the Core's
  roof, wherever a player digs through. Going down at (x, z) comes out at (x/2, z/2) in the layer below, still
  falling. Going up through a roof at (x, z) comes out at (2x, 2z) in the layer above. Each hole becomes a saved
  pair, and the far end gets a short 3x3 shaft carved through the roof rock to open air, as the Descent does today.
- **Soft gates, no flags.** The bottom of each floor is a seam rock that takes that layer's pick: Act 4 for the
  Undergarden's floor and endgame for the Nether's floor.

## Through the centre

The Core's floor faces the very centre. A hole dug through it at distance c on a bearing opens onto the underside of
the floor on the opposite side, at **625 - c on the bearing + 180°**. The player goes down, turns over, and comes up
(`SeeThroughPortals.Turn.FLIP`: the half turn about the east-west axis, which keeps the player unmirrored). This map
is its own inverse. It sends the centre column to the south pole (the Rising's Core mouth), so the polar axis runs
on from the Foundry:

Descent → Undergarden centre → Nether centre → Core centre → through the centre → Core south pole → the Rising →
the overworld's south pole.

From anywhere else, crossing the centre comes out in the Core's far half. From there a player climbs the roofs at
twice the coordinates each time, back to the Undergarden, and leaves by either pole.

In the overworld's own terms, the antipode of a point at distance r on a bearing is 10,000 - r on the opposite
bearing. The Wake (0 to 1,200) sits opposite the outer Outlands (8,800 to 10,000).

## The Core

A small dimension for the endgame (Act 10). This plan gives it a disc of 625, a roof the Nether's floor opens onto,
and a floor at the very centre. The endgame content gets its own plan.

## Exile Portals

Immersive Portals left the pack for its cost (#1228): it reroutes every block raycast, overwrites entity tracking,
runs extra world renderers, and needed four patches against Sable. Ian (2026-12-01): see-through portals are
"specifically for this case; portals to other realms; and ziggurats", and "feel free to make your own version since
we can constrain and optimize it for very specific cases". `mods/exile-portals` is that version. It is the
implementation behind Exile Core's `compat/portals/SeeThroughPortals`, so every caller keeps its plain teleport when
the mod is absent.

| Constraint | What it saves |
|---|---|
| Windows only: static, axis-aligned rectangles up to 8x8, each with a far end and a `Turn` (NONE, FLIP, YAW_*) | No moving or rotating portal math. Dimensions scale only where the far end is, never local geometry |
| The far side is a box: a few chunks round the far end, ticketed only while a player is within 64 blocks; sections sent once, then block deltas | No second client world and no extra chunk manager |
| One mesh per window, drawn through a stencil after solid terrain; at most two windows a frame, nearest first | Bounded frame cost |
| No recursion: a window seen through a window shows its glow | No nested render passes |
| Crossing: the server moves a player when their eyes cross the plane, keeping speed and heading turned by the window's Turn. The client skips the loading screen and draws the far box until the chunks arrive. Items and mobs cross by plain teleport | No cross-dimension entity tracking |
| No global hooks: no raycast or entity-tracking overwrites, no Sable patches | What sank Immersive Portals |

**Riskiest first (the spike):** whether our own mesh draws correctly inside a stencil with Sodium, and with Iris and
a shaderpack (otherwise: an unshaded draw or a glow while shaders are on), and whether a dimension-changing crossing
can hide the loading screen.

**Consumers:** the Descent and Ascent; the seams, the Core's floor and the Rising; realm portals (the Twilight Forest
pool and the other realm gates); the ziggurat's lit Egress Stone, which shows the foot. Factory doors keep their
teleport. The Fold (#681, #721) needs mirrors, scaling and loops, which this design leaves out on purpose.

## Phases

1. #1571 Exile Portals spike, a remote-volume window under Sodium and Iris.
2. #1572 Exile Portals: windows, far-side sync, render and crossing.
3. #1573 the Descent lands in the Undergarden; Undergarden portals never light.
4. #1574 layer seams: dig through a floor into the layer below.
5. #1575 the Core dimension and the crossing through the centre.
6. #1576 the Rising, the south-pole shaft with mouths in every layer.
7. #1577 realm portals and the ziggurat's Egress on Exile Portals.

#1573, #1574, #1575 and #1576 work with plain teleports before #1572 lands, and become see-through when it does.

## Calls

Ian's, 2026-12-01:

1. **The layers:** overworld, then the Undergarden, then the Nether, then a small Core dimension for the endgame.
2. **The poles:** the Foundry descends into the Undergarden; its antipode rises. These are the only two ways between
   the overworld and the underground.
3. **The Rising's mouths** (card): at every layer's rim, not only from the Core. Recommended was "only from the
   Core", which would have kept the Outlands out of reach from the Undergarden; Ian chose access, gated by danger.
4. **The Core's size** (card): 1:16, radius 625.
5. **See-through portals:** our own constrained mod (Exile Portals), for the globe, realm portals and ziggurats.
   Immersive Portals stays out (#1228).

Defaults applied:

- a. The south pole is due south (+z) on every rim.
- b. The overworld's south pole is a sea stack in the Boundary Seas at (0, 10,000).
- c. The overworld hatch opens from below first.
- d. Seams open anywhere a floor is dug through, with the scales above. Seam rock takes an Act 4 pick in the
  Undergarden and an endgame pick in the Nether.
- e. Acts unchanged; no ledger rows move.
- f. The lower layers don't wrap; they keep the edge wind.
- g. Worlds whose Descent already opened onto the Nether are re-pointed on start.
- h. Design call "undergarden" 3 (its portal frame of deepslate masonry) is superseded: the frame never lights.
