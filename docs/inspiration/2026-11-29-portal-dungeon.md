# The Fold: a dungeon built on Immersive Portals

Ian, 2026-11-29: "I definitely want some sort of dungeon or structure that uses immersive portals to make it extra
fucky." This is the draft; [#681](https://github.com/cybersicilian/friendsgiving-mc-27/issues/681) tracks it. Calls that are Ian's are listed at the end and asked as cards.

## The idea in one line

A small artificer outpost (a 7x7 stone hut on the surface) whose door opens on halls far too big for it. Inside, space
is folded with see-through portals. Every room uses **one** portal trick, and the tricks build up toward a boss fought
in a room whose walls wrap around.

## What Immersive Portals can do here (checked in the installed 6.0.7 jar)

| Trick | In the pack today | Notes |
| --- | --- | --- |
| See-through doorway, same dimension or another | yes | Exile Core `compat/portals/SeeThroughPortals` already opens these (`Link`, `Face`, `Turn`) |
| Rotated far side (quarter and half turns) | yes, in the mod | our `Turn` has only `NONE` and `FLIP`; needs quarter turns added |
| Mirrors (real reflections) | yes, in the mod | `qouteall/imm_ptl/core/portal/Mirror`; the pack's config keeps players from making them, so we place them |
| Scaled view (a small window onto a big place) | yes, view only | crossing a scaled portal and changing size needs **Pehkui**, which isn't in the pack |
| Gravity change on crossing | no | needs Gravity Changer, which isn't in the pack (and isn't on NeoForge 1.21.1). Out of scope |

## The rooms (one trick each)

1. **The Threshold** (bigger on the inside). The hut's door is a portal into the dungeon proper, built sealed in stone
   in one shared pocket dimension (`exile_frontier:the_fold`, Ian's call). Each Fold gets its own plot there, keyed to
   its hut. From outside you can walk round the hut and look through the doorway into a hall that can't fit. The
   pocket dimension is void, so windows show nothing around the halls. Its memory cost is measured against the 8 GB
   budget (`docs/memory-budget.md`, #443).
2. **The Long Hall** (a loop). A corridor whose far end opens back on its own start. You see your own back down the
   hall, or a friend's back ahead of you. The way out: walk it backwards. The return portal is one-way, so turning
   round breaks the loop. The tell is fair: the floor's arrow inlay points the way you're "meant" to go.
3. **The Silvered Gallery** (mirrors, with one that isn't). A hall of real mirrors in silver frames. One frame holds no
   glass: it's a portal into a mirrored copy of the room, and whatever is in the reflection is real. Exile: SCP
   specimens (#521) can live in the reflection. The tell: a real mirror shows you; the false one doesn't.
4. **The Grate** (a drop). A floor grate looks down into a room two floors below, and stepping on the weak plates drops
   you through it. Same trick as the Foundry's impossible rooms (#293). Shared code, not a second system.
5. **The Model Room** (scale, view only). A table holds a live, scaled-down view of the whole dungeon, players
   included, like #295's map table. It shows the vault you haven't reached yet. Step into the model and you come out
   small (Pehkui, Ian's call), able to reach the vault through a gap too small for anyone full-size. You return to
   full size when you leave the room.

Rooms are pieces of a jigsaw template pool, so each Fold is laid out differently. Rooms 2 to 5 appear once each, and a
run is about 15 to 25 minutes for a group of four.

## The boss: the Hinge

A boss fight is the one place where lean gives way to epic (Ian: memorable and challenging, but fair; `docs/bosses/BRIEF.md`). The arena is
a square room whose four walls are portals to the opposite wall, so the room wraps like a torus. You can see the boss
through any wall, and its shots (and yours) cross the room the long way.

- **Phase 1, the wrap.** The Hinge (a jointed brass-and-glass construct) fires bolts that leave through one wall and
  come in through the opposite one. Tell: the exit wall's rim lights a beat before the bolt arrives.
- **Phase 2, the twist.** The portal pairs turn a quarter, so north now leads to east. Each pair's rims share one
  colour, and the colours move with them, so the new wiring is always on show.
- **Phase 3, the fold.** The Hinge splits into two halves on opposite sides of a wrap and fights from both. Kill them
  close together in time, or the survivor rebuilds the other.
- **Fair by construction.** Nothing comes through a portal without its rim lighting first. There's no portal you can't
  tell from a wall in the arena. The exit door is a plain door, not a portal.

## How it's built (reuse first)

- **One general piece: the portal anchor.** A marker block in a structure template carries a pair id, a face size and a
  `Turn`. When the structure's chunk loads, the server pairs anchors by id and opens a `SeeThroughPortals.Link`. This
  is the primitive for the Fold, #291 to #295, #293's impossible rooms and any later structure. A template author wires
  portals in NBT and writes no Java.
- **Additions to `SeeThroughPortals`:** a wall `Face` factory, quarter turns in `Turn`, `mirror(face)`, a one-way flag
  (most of this exists already as `bothWays`) and a scaled link for the Model Room (with `teleportChangesScale`, which goes through Pehkui). Only `ImmersivePortalsBridge`
  touches Immersive Portals types, as now.
- **Without Immersive Portals** the anchors become plain teleport pads (the same fallback the Descent uses), and
  mirrors become glass. Without Pehkui the Model Room is a window and the vault gap is a door. Fewer tricks, but the dungeon still plays.
- **Performance:** at most two portals on screen in any room (Immersive Portals renders each one), and the Model Room's
  view is capped in distance. Frame time is checked on Ian's Mac in the deferred boot (#632).
- **Lootr** chests, coins of the act, no gear (rule 6), no XP (rule 8). The reward's one verb is a call below.

## Calls (ruled by Ian, 2026-11-29)

1. **Act 7, Outlands ring**, beside the Harbinger's factory. The Fold's drop opens AE2 spatial storage (`ae2:spatial`),
   the pack's other "space folded into a box" system.
2. **The Hinge is in**: the Fold ends in its own boss.
3. **Add Pehkui**: the Model Room shrinks you when you step in. Before it's added, check that a NeoForge 1.21.1 build
   exists and how it handles scaled mob hitboxes (Better Combat, Tinkers reach). Add a roster row. It's one more core mod.
4. **A pocket dimension**: one shared dimension holds every Fold's interior, so windows can show void. Count it against
   the memory budget.

## Tracking

[#681](https://github.com/cybersicilian/friendsgiving-mc-27/issues/681) tracks this design. It links #293 (impossible rooms, shares the anchor), #295 (the map table, shares the scaled
view) and #526 (see-through doorways for other mods). Boss tests are deferred to #632 like every other boot check.
