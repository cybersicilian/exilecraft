package com.cybersicilian.exile_frontier.boss.kaplan;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Kaplan's ground in Kaplan's Keep, measured from the keep's origin (the Core's centre, at walk level): x east, z south,
 * y up. The numbers are the keep's own ({@code KeepPlan} in Exile Wilderness, which Frontier doesn't depend on, so they
 * are copied here and must move with it): the Great Span's five oak bays, 11 deep on stone piers 3 deep, 31 wide; bay 0
 * by the landing, bay 4 (the King's Bay) by the dais. A bay's deck is the course under walk level and its bearers the
 * course under that. Each bay is held by four keys at its corners, pinned through the outer bearers' ends on its sills.
 * A GameTest lays a Span of its own at an origin of its own.
 */
public record KaplanArena(BlockPos origin) {
    public static final int BAYS = 5;
    /** The King's Bay, by the dais: where he kneels. */
    public static final int KINGS_BAY = BAYS - 1;
    public static final int BAY = 11;
    public static final int PIER = 3;
    public static final int SPAN_HALF = 15;
    /** The bearers under each bay run north-south at these x; the outer two take the keys. */
    public static final int[] BEARERS = {-12, -8, -4, 0, 4, 8, 12};
    static final int KEY_X = 12;
    /** Bay 0's south sill, the Pit's south edge. */
    static final int PIT_SOUTH = -5;
    /** The deck's course and the bearers' course, under walk level (y 0). */
    static final int DECK = -1;
    static final int BEARER = -2;
    /** He stands this deep when he has gone down with a bay: in the lava, whose top is 41 below the deck. */
    static final int WADE = -49;
    /** The fight floor, roughly: the Pit Hall and the Bailey, from the lava to the walls' top. */
    private static final int FLOOR_HALF = 46;
    private static final int FLOOR_NORTH = -92;
    private static final int FLOOR_SOUTH = 39;
    private static final int FLOOR_BOTTOM = -41;
    private static final int FLOOR_TOP = 56;
    /** The dais (KeepPlan.DAIS: x ±24, z -92 to -72), the throne's z, and the Pit's half width. */
    static final int DAIS_HALF = 24, DAIS_NORTH = -92, DAIS_SOUTH = -72, THRONE_Z = -84, PIT_HALF = 24;
    /** Keys per bay, one at each corner. */
    public static final int KEYS = 4;

    /** The south (largest) z of bay i, relative to the origin. */
    public static int baySouth(int bay) {
        return PIT_SOUTH - bay * (BAY + PIER);
    }

    /** The north (smallest) z of bay i, relative to the origin. */
    public static int bayNorth(int bay) {
        return baySouth(bay) - BAY + 1;
    }

    /** Where a foot or a planted stance stands on bay i: the middle of its middle row. */
    public double bayZ(int bay) {
        return origin.getZ() + bayNorth(bay) + BAY / 2 + 0.5;
    }

    /** The Span's middle line, where he walks. */
    public double x() {
        return origin.getX() + 0.5;
    }

    public double walkY() {
        return origin.getY();
    }

    public double wadeY() {
        return origin.getY() + WADE;
    }

    /** Bay i's timber: its deck and the bearers under it, between its piers. */
    public BoundingBox bayBox(int bay) {
        return new BoundingBox(origin.getX() - SPAN_HALF, origin.getY() + BEARER, origin.getZ() + bayNorth(bay),
                origin.getX() + SPAN_HALF, origin.getY() + DECK, origin.getZ() + baySouth(bay));
    }

    /** The air over bay i's deck, where a player standing on it is. */
    public AABB overBay(int bay) {
        return new AABB(origin.getX() - SPAN_HALF, origin.getY(), origin.getZ() + bayNorth(bay),
                origin.getX() + SPAN_HALF + 1, origin.getY() + 4, origin.getZ() + baySouth(bay) + 1);
    }

    /** The air over the whole Span, piers and all. */
    public AABB overSpan() {
        return overBay(0).minmax(overBay(KINGS_BAY));
    }

    /** Key {@code corner} of bay i (bit 0: east side; bit 1: south sill), standing on the deck at a bearer's end. */
    public Vec3 key(int bay, int corner) {
        int x = (corner & 1) == 0 ? -KEY_X : KEY_X;
        int z = (corner & 2) == 0 ? bayNorth(bay) : baySouth(bay);
        return new Vec3(origin.getX() + x + 0.5, origin.getY(), origin.getZ() + z + 0.5);
    }

    /** The fight floor: the Pit Hall and the Bailey, from the lava to the walls' top. */
    public AABB floor() {
        return new AABB(origin.getX() - FLOOR_HALF, origin.getY() + FLOOR_BOTTOM, origin.getZ() + FLOOR_NORTH,
                origin.getX() + FLOOR_HALF + 1, origin.getY() + FLOOR_TOP, origin.getZ() + FLOOR_SOUTH + 1);
    }

    /** The dais and Einhar's throne, north of the King's Bay (KeepPlan.DAIS): whoever stands here is a trespasser. */
    public AABB dais() {
        return new AABB(origin.getX() - DAIS_HALF, origin.getY(), origin.getZ() + DAIS_NORTH,
                origin.getX() + DAIS_HALF + 1, origin.getY() + 16, origin.getZ() + DAIS_SOUTH + 1);
    }

    /** The throne's back, where its ten bands light (KeepPlan.THRONE_Z). */
    public Vec3 throne() {
        return new Vec3(x(), origin.getY() + 8.0, origin.getZ() + THRONE_Z + 0.5);
    }

    /** The Pit under the Span, from the lava up to the deck: where the ash hoist hooks whoever fell. */
    public AABB pit() {
        return new AABB(origin.getX() - PIT_HALF, origin.getY() + FLOOR_BOTTOM - 8, origin.getZ() + bayNorth(KINGS_BAY),
                origin.getX() + PIT_HALF + 1, origin.getY() + DECK, origin.getZ() + PIT_SOUTH + 1);
    }

    /** The landing south of bay 0, where the hoist sets a fallen player down. */
    public Vec3 landing() {
        return new Vec3(x(), walkY(), origin.getZ() + PIT_SOUTH + 5.5);
    }

    /** The bay whose stance is nearest z: bay 0 for anywhere south of the Span, the King's Bay north of it. */
    public int nearestBay(double z) {
        int best = 0;
        for (int b = 1; b < BAYS; b++) {
            if (Math.abs(bayZ(b) - z) < Math.abs(bayZ(best) - z)) best = b;
        }
        return best;
    }

    /** The origin his first stance implies: he kneels in the middle of the King's Bay. */
    static KaplanArena kneelingAt(Vec3 at) {
        BlockPos p = BlockPos.containing(at);
        return new KaplanArena(new BlockPos(p.getX(), p.getY(), p.getZ() - (bayNorth(KINGS_BAY) + BAY / 2)));
    }
}
