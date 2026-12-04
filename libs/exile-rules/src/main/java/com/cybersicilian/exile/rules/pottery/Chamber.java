package com.cybersicilian.exile.rules.pottery;

/**
 * The shape checks for a built multiblock with a hollow inside: a kiln's chamber (a closed box behind its hatch) and a
 * blast furnace's shaft (an open-topped walled column above its hearth). Pure geometry over {@link Grid}, so it runs on
 * a level or on a test grid.
 *
 * <p>Edges and corners of a kiln's shell don't count, as in a Tinkers smeltery: only the faces must be wall.
 */
public final class Chamber {
    private Chamber() {}

    /** What the scan reads about a position. */
    public interface Grid {
        /** Air (or anything a piece can stand in). */
        boolean open(int x, int y, int z);

        /** A block that counts as this multiblock's wall (the controller counts too). */
        boolean wall(int x, int y, int z);
    }

    /** An inclusive box of interior positions. */
    public record Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        public int sizeX() { return maxX - minX + 1; }
        public int sizeY() { return maxY - minY + 1; }
        public int sizeZ() { return maxZ - minZ + 1; }
        public int volume() { return sizeX() * sizeY() * sizeZ(); }
    }

    /** Why a scan failed, and where (the first bad position), so the world can point at it. */
    public enum Problem { NO_INSIDE, TOO_BIG, NOT_HOLLOW, GAP, TOO_SHORT, CAPPED }

    /** A scan's answer: a box when formed, or the problem and its position. */
    public record Scan(Box box, Problem problem, int x, int y, int z) {
        static Scan ok(Box box) { return new Scan(box, null, 0, 0, 0); }
        static Scan fail(Problem p, int x, int y, int z) { return new Scan(null, p, x, y, z); }
        public boolean formed() { return box != null; }
    }

    /**
     * The closed box whose inside starts at (x, y, z), the position just behind the controller. It grows along each axis
     * while the cells stay open, up to {@code maxInner} per axis; then every inside cell must be open and every face
     * cell of the shell must be wall.
     */
    public static Scan box(Grid g, int x, int y, int z, int maxInner) {
        if (!g.open(x, y, z)) return Scan.fail(Problem.NO_INSIDE, x, y, z);
        int minX = reach(g, x, y, z, -1, 0, 0, maxInner), maxX = reach(g, x, y, z, 1, 0, 0, maxInner);
        int minY = reach(g, x, y, z, 0, -1, 0, maxInner), maxY = reach(g, x, y, z, 0, 1, 0, maxInner);
        int minZ = reach(g, x, y, z, 0, 0, -1, maxInner), maxZ = reach(g, x, y, z, 0, 0, 1, maxInner);
        Box b = new Box(x + minX, y + minY, z + minZ, x + maxX, y + maxY, z + maxZ);
        if (b.sizeX() > maxInner || b.sizeY() > maxInner || b.sizeZ() > maxInner) {
            return Scan.fail(Problem.TOO_BIG, x, y, z);
        }
        for (int i = b.minX(); i <= b.maxX(); i++)
            for (int j = b.minY(); j <= b.maxY(); j++)
                for (int k = b.minZ(); k <= b.maxZ(); k++)
                    if (!g.open(i, j, k)) return Scan.fail(Problem.NOT_HOLLOW, i, j, k);
        for (int i = b.minX() - 1; i <= b.maxX() + 1; i++)
            for (int j = b.minY() - 1; j <= b.maxY() + 1; j++)
                for (int k = b.minZ() - 1; k <= b.maxZ() + 1; k++) {
                    int outside = (i < b.minX() || i > b.maxX() ? 1 : 0) + (j < b.minY() || j > b.maxY() ? 1 : 0)
                            + (k < b.minZ() || k > b.maxZ() ? 1 : 0);
                    if (outside == 1 && !g.wall(i, j, k)) return Scan.fail(Problem.GAP, i, j, k);
                }
        return Scan.ok(b);
    }

    /** How far open cells run from the start along one direction (0 when the next cell is closed); one past the cap stops it. */
    private static int reach(Grid g, int x, int y, int z, int dx, int dy, int dz, int max) {
        int n = 0;
        while (n <= max && g.open(x + dx * (n + 1), y + dy * (n + 1), z + dz * (n + 1))) n++;
        return (dx + dy + dz) * n;
    }

    /**
     * The shaft above a hearth at (x, y, z): the open cells straight up, each walled on its four sides, at most
     * {@code maxHeight}. It must be at least {@code minHeight} tall and open at the top (the mouth you charge it through).
     */
    public static Scan shaft(Grid g, int x, int y, int z, int minHeight, int maxHeight) {
        int h = 0;
        while (h < maxHeight) {
            int cy = y + h + 1;
            if (!g.open(x, cy, z) || !walled(g, x, cy, z)) break;
            h++;
        }
        if (h < minHeight) {
            int cy = y + h + 1;
            if (!g.open(x, cy, z)) return Scan.fail(Problem.NOT_HOLLOW, x, cy, z);
            return Scan.fail(Problem.TOO_SHORT, x, cy, z);
        }
        if (!g.open(x, y + h + 1, z)) return Scan.fail(Problem.CAPPED, x, y + h + 1, z);
        return Scan.ok(new Box(x, y + 1, z, x, y + h, z));
    }

    private static boolean walled(Grid g, int x, int y, int z) {
        return g.wall(x + 1, y, z) && g.wall(x - 1, y, z) && g.wall(x, y, z + 1) && g.wall(x, y, z - 1);
    }
}
