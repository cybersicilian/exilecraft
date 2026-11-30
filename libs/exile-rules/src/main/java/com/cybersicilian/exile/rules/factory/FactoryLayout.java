package com.cybersicilian.exile.rules.factory;

import com.cybersicilian.exile.rules.multiblock.Facing;
import java.util.List;
import java.util.Optional;

/**
 * The geometry of factory buildings (a building bigger on the inside, after Factorissimo; Exile Core's
 * {@code multiblock.factory}). The building outside is a multiblock; its interior is a room in the factory dimension,
 * one plot per factory, always built with its front to the south. Everything here is in a box's own frame: front to
 * +z (south), as multiblock patterns are written ({@link Facing}). An exterior's local cells run from 0 to its size
 * minus one; an interior's cells run from 0 to its size minus one, with its walls one cell outside that.
 *
 * <p>What is pure here: where plot {@code n} sits, where the interior's door is, which interior wall cell a port in
 * the exterior's shell pairs with, and how far the doorway turns you.
 */
public final class FactoryLayout {
    private FactoryLayout() {}

    /** Blocks between plot origins along x and z: far enough that no two interiors share a chunk or a view. */
    public static final int PLOT_SPACING = 512;
    /** Plots per row along x before the next row starts along z. */
    public static final int PLOTS_PER_ROW = 128;
    /** The y of every plot's floor layer (the wall below the interior). */
    public static final int FLOOR_Y = 64;

    /** A box size in blocks. */
    public record Size(int width, int height, int depth) {
        public Size {
            if (width < 1 || height < 1 || depth < 1) throw new IllegalArgumentException("a factory box needs every side at least 1");
        }
    }

    /** A block position, in whichever frame the method names. */
    public record Cell(int x, int y, int z) {
        public Cell offset(int dx, int dy, int dz) { return new Cell(x + dx, y + dy, z + dz); }
    }

    /** A face of a box, with its outward normal in the box's own frame. */
    public enum Side {
        FRONT(0, 0, 1), BACK(0, 0, -1), WEST(-1, 0, 0), EAST(1, 0, 0), ROOF(0, 1, 0), FLOOR(0, -1, 0);

        public final int nx, ny, nz;

        Side(int nx, int ny, int nz) {
            this.nx = nx;
            this.ny = ny;
            this.nz = nz;
        }
    }

    /** An interior wall cell that holds a port, and the face of the room it is in (its normal points out of the room). */
    public record Port(Cell cell, Side side) {}

    /** The min corner of plot {@code n}'s walls in the factory dimension (n from 0). */
    public static Cell plotOrigin(int n) {
        if (n < 0) throw new IllegalArgumentException("plot numbers start at 0");
        return new Cell((n % PLOTS_PER_ROW) * PLOT_SPACING, FLOOR_Y, (n / PLOTS_PER_ROW) * PLOT_SPACING);
    }

    /** The interior's first cell: one in from the plot's wall corner. */
    public static Cell interiorMin(Cell origin) { return origin.offset(1, 1, 1); }

    /** The interior's last cell. */
    public static Cell interiorMax(Cell origin, Size interior) {
        return origin.offset(interior.width(), interior.height(), interior.depth());
    }

    /** The interior door's two cells, bottom first: in the front wall, centred, on the floor. */
    public static List<Cell> doorCells(Cell origin, Size interior) {
        Cell min = interiorMin(origin);
        Cell bottom = new Cell(min.x() + interior.width() / 2, min.y(), min.z() + interior.depth());
        return List.of(bottom, bottom.offset(0, 1, 0));
    }

    /**
     * Which face of the exterior shell a local cell lies on, or empty when it is inside the shell or outside it.
     * A cell on an edge or corner belongs to the first face in {@link Side} order (the front wins).
     */
    public static Optional<Side> sideOf(Cell local, Size exterior) {
        if (!inside(local, exterior)) return Optional.empty();
        if (local.z() == exterior.depth() - 1) return Optional.of(Side.FRONT);
        if (local.z() == 0) return Optional.of(Side.BACK);
        if (local.x() == 0) return Optional.of(Side.WEST);
        if (local.x() == exterior.width() - 1) return Optional.of(Side.EAST);
        if (local.y() == exterior.height() - 1) return Optional.of(Side.ROOF);
        if (local.y() == 0) return Optional.of(Side.FLOOR);
        return Optional.empty();
    }

    /**
     * The interior wall cell (in the factory dimension) that a port at {@code local} in the exterior shell pairs with:
     * the same face of the room, at the same relative place along it. A wall port's height runs over the exterior's
     * wall rows (between its floor and roof layers) and lands on the interior's rows; the front and back faces run
     * over the full width, corners included. Empty when the cell is not on the shell's surface.
     */
    public static Optional<Port> interiorPort(Cell local, Size exterior, Cell origin, Size interior) {
        Optional<Side> side = sideOf(local, exterior);
        if (side.isEmpty()) return Optional.empty();
        int x = scale(local.x(), exterior.width(), interior.width());
        int z = scale(local.z(), exterior.depth(), interior.depth());
        int y = scale(local.y() - 1, Math.max(1, exterior.height() - 2), interior.height());
        Cell c = switch (side.get()) {
            case FRONT -> new Cell(x, y, interior.depth());
            case BACK -> new Cell(x, y, -1);
            case WEST -> new Cell(-1, y, z);
            case EAST -> new Cell(interior.width(), y, z);
            case ROOF -> new Cell(x, interior.height(), z);
            case FLOOR -> new Cell(x, -1, z);
        };
        Cell min = interiorMin(origin);
        return Optional.of(new Port(min.offset(c.x(), c.y(), c.z()), side.get()));
    }

    /** Where index {@code i} of {@code from} cells falls among {@code to} cells, by their centres. */
    static int scale(int i, int from, int to) {
        int clamped = Math.max(0, Math.min(from - 1, i));
        return Math.max(0, Math.min(to - 1, (int) Math.floor((clamped + 0.5) * to / from)));
    }

    /**
     * How far the doorway turns you: quarter turns about the vertical axis, counter-clockwise seen from above (a
     * positive rotation about +y, so +x goes to -z), that bring the exterior's front direction to the interior's
     * (south). Walking in through a door facing east, you arrive walking north.
     */
    public static int yawQuarterTurns(Facing exteriorFront) {
        // A counter-clockwise quarter turn takes south to east, east to north, north to west, west to south.
        return switch (exteriorFront) {
            case SOUTH -> 0;
            case WEST -> 1;
            case NORTH -> 2;
            case EAST -> 3;
        };
    }

    /** {@code (x, z)} turned by {@code quarterTurns} counter-clockwise seen from above (as {@link #yawQuarterTurns}). */
    public static int[] turn(int x, int z, int quarterTurns) {
        int a = x, b = z;
        for (int i = 0; i < Math.floorMod(quarterTurns, 4); i++) {
            int t = a;
            a = b;
            b = -t;
        }
        return new int[] {a, b};
    }

    private static boolean inside(Cell c, Size s) {
        return c.x() >= 0 && c.y() >= 0 && c.z() >= 0 && c.x() < s.width() && c.y() < s.height() && c.z() < s.depth();
    }
}
