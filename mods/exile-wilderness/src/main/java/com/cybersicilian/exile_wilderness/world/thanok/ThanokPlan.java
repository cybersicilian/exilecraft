package com.cybersicilian.exile_wilderness.world.thanok;

import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Plinth;
import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Rect;
import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Shape;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The Mines of Thanok as numbers (docs/places/mines-of-thanok.md, #2267): the cavern, the spur the Gilded Hall stands
 * on, the magma channels cut in its floor, and where each part of the forge-city lies. Everything is measured from the
 * cavern's middle ({@code x} east, {@code z} south; {@code y} is the world's), so the terrain's density, the five
 * structures and the tests read one plan. Free of Minecraft.
 *
 * <p>Laid out, looking down with north at the top: the Gilded Hall on its spur against the north wall, a causeway of
 * stairs down from its gate; the Forge Floor across the middle, four forge-halls each astride a feeder channel that
 * runs south into the magma river; the Warrens against the west wall, the Galleries cut into the east wall, and the
 * Pithead's lift and stair coming down from the mountain in the south.
 */
public final class ThanokPlan {
    /** The cavern: 400 across; its floor, its middle and how high it rises over the middle where the land allows. */
    public static final int RADIUS = 200;
    public static final int FLOOR = -50;
    public static final int CENTRE_Y = -10;
    public static final int FULL_HEIGHT = 100;
    public static final int MIN_HEIGHT = 40;
    public static final double SQUARENESS = 2.5;
    static final double EDGE = 20.0;
    /** The floor is solid this far out and this deep, whatever caves the terrain had under it. */
    static final int FLOOR_REACH = RADIUS - 8;
    static final int FLOOR_DEEP = 6;

    /** The overseers' spur: solid rock up to {@link #SPUR_TOP}, spreading below; the hall's ground is one above it. */
    public static final Rect SPUR = new Rect(-38, 38, -158, -82);
    public static final int SPUR_TOP = -21;
    public static final int HALL_Y = SPUR_TOP + 1;
    static final double SPUR_TALUS = 0.3;
    /** The Gilded Hall's middle, and the Warrens'. */
    public static final int HALL_Z = -120;
    public static final int WARRENS_X = -132;
    /** The causeway: stairs from the floor at {@link #CAUSEWAY_FOOT} up to the spur's edge, {@link #CAUSEWAY_HALF} each side of x 0. */
    public static final int CAUSEWAY_FOOT = SPUR.maxZ() + (HALL_Y - FLOOR);
    public static final int CAUSEWAY_HALF = 2;

    /** The magma river along z, and the feeders that run into it from the north under the forge-halls. */
    public static final int RIVER_Z = 48;
    public static final int RIVER_HALF = 4;
    public static final int RIVER_REACH = 176;
    public static final int[] FEEDERS = {-72, -24, 24, 72};
    public static final int FEEDER_HALF = 2;
    public static final int FEEDER_NORTH = -44;
    /** The rock under a channel, and the highest lava in it: four blocks below where you walk. */
    public static final int CHANNEL_BED = -58;
    public static final int LAVA_TOP = -55;
    /** Where the river is bridged. */
    public static final int[] BRIDGES = {-96, -48, 0, 48, 96};
    public static final int BRIDGE_HALF = 2;

    /** A forge-hall stands astride each feeder between these, ten blocks either side of it. */
    public static final int FORGE_NORTH = -27;
    public static final int FORGE_SOUTH = 3;
    public static final int FORGE_HALF = 10;
    /** The feeders are decked from the halls' north walls to here: the halls' floors, their aprons and the ore rail. */
    public static final int DECK_SOUTH = 10;
    public static final int RAIL_Z = 8;

    /** The Pithead's lift comes down here; its stair tower stands {@link #STAIR_DX} east of it. */
    public static final int PITHEAD_Z = 130;
    public static final int STAIR_DX = 12;

    /** The Galleries: three levels of adits into the east wall, {@link #TIER_RISE} apart. */
    public static final int GALLERY_X = 172;
    public static final int GALLERY_END = 232;
    public static final int TIER_RISE = 12;
    public static final int TIERS = 3;

    private ThanokPlan() {
    }

    /**
     * The parts, each a structure of its own (a start reaches eight chunks, and the cavern is wider). {@code dx},
     * {@code dz}: where its start stands from the cavern's middle. {@code area}: the columns it draws.
     */
    public enum Part {
        FORGE_FLOOR(0, 0, new Rect(-112, 112, -60, 64), FLOOR - 12, FLOOR + 26),
        GILDED_HALL(0, -110, new Rect(-44, 44, -164, -50), FLOOR - 14, HALL_Y + 44),
        WARRENS(WARRENS_X, 0, new Rect(WARRENS_X - 40, WARRENS_X + 40, -40, 40), FLOOR - 4, FLOOR + 30),
        GALLERIES(190, 0, new Rect(150, 236, -40, 40), FLOOR - 4, FLOOR + TIER_RISE * TIERS + 6),
        PITHEAD(0, PITHEAD_Z, new Rect(-18, STAIR_DX + 18, PITHEAD_Z - 18, PITHEAD_Z + 18), FLOOR - 4, 0);

        public final int dx;
        public final int dz;
        public final Rect area;
        public final int minY;
        /** The highest block drawn; the Pithead's is measured from the land instead. */
        public final int maxY;

        Part(int dx, int dz, Rect area, int minY, int maxY) {
            this.dx = dx;
            this.dz = dz;
            this.area = area;
            this.minY = minY;
            this.maxY = maxY;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Optional<Part> byId(String id) {
            for (Part p : values()) {
                if (p.id().equals(id)) {
                    return Optional.of(p);
                }
            }
            return Optional.empty();
        }
    }

    /** The cavern and its spur round a middle at (x, z) in the world, {@code height} high over the middle. */
    public static Shape shape(int x, int z, int height) {
        Plinth spur = new Plinth(new Rect(x + SPUR.minX(), x + SPUR.maxX(), z + SPUR.minZ(), z + SPUR.maxZ()), SPUR_TOP,
                SPUR_TALUS, 4.0, List.of());
        return new Shape(x, z, RADIUS, CENTRE_Y, height, FLOOR, SQUARENESS, EDGE, Optional.of(spur));
    }

    /** Whether a column, measured from the cavern's middle, is magma channel. */
    public static boolean channel(int lx, int lz) {
        if (Math.abs(lz - RIVER_Z) <= RIVER_HALF && Math.abs(lx) <= RIVER_REACH) {
            return true;
        }
        return feeder(lx, lz) != Integer.MIN_VALUE;
    }

    /** The feeder a column lies in (its x), or {@link Integer#MIN_VALUE}. */
    public static int feeder(int lx, int lz) {
        if (lz < FEEDER_NORTH || lz > RIVER_Z) {
            return Integer.MIN_VALUE;
        }
        for (int fx : FEEDERS) {
            if (Math.abs(lx - fx) <= FEEDER_HALF) {
                return fx;
            }
        }
        return Integer.MIN_VALUE;
    }

    /** Whether a column stands on a channel's bank: not channel itself, with channel beside it. */
    public static boolean bank(int lx, int lz) {
        return !channel(lx, lz) && (channel(lx + 1, lz) || channel(lx - 1, lz) || channel(lx, lz + 1) || channel(lx, lz - 1));
    }

    /** The river bridge a column is on (its x), or {@link Integer#MIN_VALUE}; bridges reach one block onto each bank. */
    public static int bridge(int lx, int lz) {
        if (Math.abs(lz - RIVER_Z) > RIVER_HALF + 1) {
            return Integer.MIN_VALUE;
        }
        for (int bx : BRIDGES) {
            if (Math.abs(lx - bx) <= BRIDGE_HALF) {
                return bx;
            }
        }
        return Integer.MIN_VALUE;
    }

    /** Whether a feeder column is covered: under a forge-hall, its apron or the ore rail. */
    public static boolean decked(int lx, int lz) {
        return feeder(lx, lz) != Integer.MIN_VALUE && lz >= FORGE_NORTH && lz <= DECK_SOUTH;
    }

    /**
     * The terrain's density with the mines cut into it: the cavern and spur ({@link Shape}), a sound floor under it,
     * and the channels cut down to their bed. Below y -54 the overworld fills open rock with lava, so a channel holds
     * magma the moment it is cut.
     */
    public static double apply(Shape shape, int bx, int by, int bz, double terrain) {
        double v = shape.apply(bx, by, bz, terrain);
        if (by >= FLOOR || by < CHANNEL_BED - FLOOR_DEEP) {
            return v;
        }
        int lx = bx - shape.x();
        int lz = bz - shape.z();
        if (Math.abs(lx) > FLOOR_REACH || Math.abs(lz) > FLOOR_REACH || Math.hypot(lx, lz) > FLOOR_REACH) {
            return v;
        }
        if (channel(lx, lz)) {
            return by > CHANNEL_BED ? Math.min(v, -0.5) : Math.max(v, 0.5);
        }
        return by >= FLOOR - FLOOR_DEEP ? Math.max(v, 0.5) : v;
    }

    /** Whether a block is inside the cavern's dry zone: no aquifer floods it. */
    public static boolean dry(Shape shape, int bx, int by, int bz) {
        return by >= CHANNEL_BED - 16 && by <= shape.centreY() + shape.height() + 32
                && Math.hypot(bx - shape.x(), bz - shape.z()) <= shape.radius() + 40;
    }

    /** The y of the cavern's roof over a column (the first rock), by its own curve; the floor outside the cavern. */
    public static int roof(int lx, int lz, int height) {
        double share = Math.hypot(lx, lz) / RADIUS;
        if (share >= 1) {
            return FLOOR;
        }
        double h = Math.pow(share, SQUARENESS);
        return CENTRE_Y + (int) Math.floor(height * Math.pow(1 - h, 1 / SQUARENESS));
    }
}
