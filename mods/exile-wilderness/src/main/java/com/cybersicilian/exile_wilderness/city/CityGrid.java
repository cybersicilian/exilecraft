package com.cybersicilian.exile_wilderness.city;

/**
 * What lies on each cell of a city's square (-r..r on both axes): open ground, a street, the wall, a building, and
 * how high its ground stands above the city's base (0 everywhere but in a terraced city). The planner writes it; the
 * world adapter paves and builds from it.
 */
public final class CityGrid {
    public static final byte OUTSIDE = 0;
    public static final byte OPEN = 1;
    public static final byte LANE = 2;
    public static final byte AVENUE = 3;
    public static final byte PLAZA = 4;
    public static final byte WALL = 5;
    public static final byte TOWER = 6;
    public static final byte GATE = 7;
    public static final byte BUILDING = 8;
    /** Kept clear round a building: its yard and the alley to the next. */
    public static final byte YARD = 9;
    /** A terrace's edge: a retaining wall standing over lower ground beside it, with a parapet on top. */
    public static final byte LEDGE = 10;

    public final int r;
    private final byte[] cells;
    private final short[] owner;
    private final short[] height;

    public CityGrid(int r) {
        this.r = r;
        int n = 2 * r + 1;
        this.cells = new byte[n * n];
        this.owner = new short[n * n];
        java.util.Arrays.fill(owner, (short) -1);
        this.height = new short[n * n];
    }

    public boolean in(int x, int z) {
        return x >= -r && x <= r && z >= -r && z <= r;
    }

    private int at(int x, int z) {
        return (z + r) * (2 * r + 1) + (x + r);
    }

    public byte get(int x, int z) {
        return in(x, z) ? cells[at(x, z)] : OUTSIDE;
    }

    public void set(int x, int z, byte v) {
        if (in(x, z)) {
            cells[at(x, z)] = v;
        }
    }

    /** Sets v only where the cell is currently {@code over}. */
    public void paint(int x, int z, byte over, byte v) {
        if (in(x, z) && cells[at(x, z)] == over) {
            cells[at(x, z)] = v;
        }
    }

    /** How far the cell's ground stands above the city's base: its paving's top is at height - 1. */
    public int height(int x, int z) {
        return in(x, z) ? height[at(x, z)] : 0;
    }

    public void height(int x, int z, int h) {
        if (in(x, z)) {
            height[at(x, z)] = (short) h;
        }
    }

    public int owner(int x, int z) {
        return in(x, z) ? owner[at(x, z)] : -1;
    }

    public void claim(Rect rect, int building, int yard) {
        for (int x = rect.x0() - yard; x <= rect.x1() + yard; x++) {
            for (int z = rect.z0() - yard; z <= rect.z1() + yard; z++) {
                if (!in(x, z)) {
                    continue;
                }
                if (rect.contains(x, z)) {
                    cells[at(x, z)] = BUILDING;
                    owner[at(x, z)] = (short) building;
                } else if (cells[at(x, z)] == OPEN) {
                    cells[at(x, z)] = YARD;
                }
            }
        }
    }

    /** Whether every cell of the rect is open ground. */
    public boolean open(Rect rect) {
        for (int x = rect.x0(); x <= rect.x1(); x++) {
            for (int z = rect.z0(); z <= rect.z1(); z++) {
                if (get(x, z) != OPEN) {
                    return false;
                }
            }
        }
        return true;
    }

    public static boolean street(byte v) {
        return v == LANE || v == AVENUE || v == PLAZA || v == GATE;
    }

    public int count(byte v) {
        int c = 0;
        for (byte b : cells) {
            if (b == v) {
                c++;
            }
        }
        return c;
    }
}
