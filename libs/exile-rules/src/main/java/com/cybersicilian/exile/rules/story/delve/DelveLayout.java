package com.cybersicilian.exile.rules.story.delve;

import com.cybersicilian.exile.rules.story.Ref;

import java.util.List;
import java.util.Optional;

/**
 * A delve laid out in block space (docs/emergent-dungeons.md § Calls: "quasi procedurally generated"): the
 * {@link Delve} fixes which rooms there are, what they hold and how they join; the layout gives each room a box, each
 * passage a walkable path and each content a cell, seeded by the world seed and the site, so one world always lays a
 * site the same way. Coordinates are local to the plot's origin: x and z from 0 to {@link #PLOT} - 1, y from 0 (the
 * plot's floor level) up; +z runs inward from the entrance. {@link Layouts#lay} makes it.
 *
 * @param rooms     one box per room of the delve, in the delve's room order
 * @param corridors one per passage of the delve, in its order
 * @param things    one cell per content of the delve, each inside its room's box
 * @param entrance  where a player arrives: a floor cell inside the threshold room, facing +z
 * @param halls     the architecture around the history's rooms ({@link Halls}): burial niches, traps, the way back
 */
public record DelveLayout(Ref.SiteRef site, Cell entrance, List<Box> rooms, List<Corridor> corridors,
                          List<Thing> things, Halls.Dress halls, List<SetPiece.Placement> pieces) {
    /** The side of a plot, in blocks; every cell of a layout lies within it, y within {@link #HEIGHT}. */
    public static final int PLOT = 128, HEIGHT = 48;

    public DelveLayout(Ref.SiteRef site, Cell entrance, List<Box> rooms, List<Corridor> corridors,
                       List<Thing> things, Halls.Dress halls) {
        this(site, entrance, rooms, corridors, things, halls, List.of());
    }

    public DelveLayout {
        rooms = List.copyOf(rooms);
        corridors = List.copyOf(corridors);
        things = List.copyOf(things);
        pieces = pieces == null ? List.of() : List.copyOf(pieces);
    }

    /** A block cell, local to the plot. */
    public record Cell(int x, int y, int z) {
    }

    /**
     * A room's air: every cell from {@code min} to {@code max} inclusive is open, its floor at {@code min.y - 1}, its
     * walls and ceiling one block outside the box.
     */
    public record Box(int room, Cell min, Cell max) {
        public boolean contains(Cell c) {
            return c.x() >= min.x() && c.x() <= max.x() && c.y() >= min.y() && c.y() <= max.y()
                    && c.z() >= min.z() && c.z() <= max.z();
        }
    }

    /**
     * The way between two rooms: the floor cells walked, each open for two blocks up, from a cell on the outer room's
     * wall line to one on the inner room's, each step one block across (and at most one block up or down: a stair).
     */
    public record Corridor(int from, int to, List<Cell> path) {
        public Corridor {
            path = List.copyOf(path);
        }
    }

    /** Where one content stands: the room, the content's index in that room's contents, and its floor cell. */
    public record Thing(int room, int index, Cell at) {
    }

    public Optional<Box> box(int room) {
        return rooms.stream().filter(b -> b.room() == room).findFirst();
    }

    /** The room a local cell lies in, if any: how objectives anchored to a room are met (see {@link Anchors}). */
    public Optional<Box> roomAt(Cell c) {
        return rooms.stream().filter(b -> b.contains(c)).findFirst();
    }
}
