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
    /** The six fire cages (KeepPlan.CAGE_X, CAGE_Z, CAGE_Y): on chains over the Pit's side gaps, beside his hood. */
    static final int CAGE_X = 20, CAGE_Y = 34;
    static final int[] CAGE_Z = {-12, -40, -64};
    public static final int CAGES = 2 * CAGE_Z.length;
    /** The Bailey's four charcoal clamps (KeepWards.bailey: mounds at x +-18, z 17 and 31, a campfire on top at y 4). */
    static final int[][] CLAMPS = {{-18, 17}, {18, 17}, {-18, 31}, {18, 31}};
    static final int CLAMP_TOP = 4;
    /** The Pit Gate through the inner wall (KeepPlan.INNER_WALL, z 0 to 8) and the donjon's postern (KeepPlan.POSTERN_X). */
    static final int PIT_GATE_Z = 4, POSTERN_X = 20, POSTERN_Z = -92;
    /** The dais lip's rows that crumble while he hangs from it, from its south edge in. */
    static final int LIP_ROWS = 5;
    /** The throne's back and crown (KeepHall.throne: x +-8, y 9 to 36, the dais' two northmost rows). */
    static final int THRONE_HALF = 8, THRONE_BACK_FROM = 9, THRONE_BACK_TOP = 36;
    /** The seal's middle and reach: the Pit Hall and the Bailey together, gatehouse to donjon (KeepPlan.CURTAIN). */
    static final int SEAL_Z = -26;
    static final double SEAL_RADIUS = 82.0;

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

    /** Fire cage i (0 to 5): its brazier's block; even ones hang west of the Span, odd ones east. */
    public BlockPos cage(int i) {
        return origin.offset(i % 2 == 0 ? -CAGE_X : CAGE_X, CAGE_Y, CAGE_Z[i / 2]);
    }

    /** Cage i's bars, brazier and fire: what a snapped chain drops. */
    public BoundingBox cageBox(int i) {
        BlockPos c = cage(i);
        return new BoundingBox(c.getX() - 1, c.getY() - 1, c.getZ() - 1, c.getX() + 1, c.getY() + 1, c.getZ() + 1);
    }

    /** Bailey clamp i (0 to 3): the campfire on its mound's crown. */
    public BlockPos clamp(int i) {
        return origin.offset(CLAMPS[i][0], CLAMP_TOP, CLAMPS[i][1]);
    }

    /** Where a collier comes onto the fight floor: inside the Pit Gate, or the postern's mouth on the dais. */
    public Vec3 gate(boolean postern) {
        return postern ? new Vec3(origin.getX() + POSTERN_X + 0.5, walkY(), origin.getZ() + POSTERN_Z + 0.5)
                : new Vec3(x(), walkY(), origin.getZ() + PIT_GATE_Z + 0.5);
    }

    /** Row {@code row} of the dais lip (0 its south edge), the paving he hangs from: one course, the Span's width. */
    public BoundingBox lipRow(int row) {
        int z = origin.getZ() + DAIS_SOUTH - row;
        return new BoundingBox(origin.getX() - SPAN_HALF, origin.getY() + DECK, z, origin.getX() + SPAN_HALF,
                origin.getY() + DECK, z);
    }

    /** The throne's back and crown, which topple after him. */
    public BoundingBox throneBack() {
        return new BoundingBox(origin.getX() - THRONE_HALF, origin.getY() + THRONE_BACK_FROM, origin.getZ() + DAIS_NORTH,
                origin.getX() + THRONE_HALF, origin.getY() + THRONE_BACK_TOP, origin.getZ() + DAIS_NORTH + 1);
    }

    /** Where the Hollow seal stands: round the Pit Hall and the Bailey together. */
    public Vec3 sealCentre() {
        return new Vec3(x(), walkY(), origin.getZ() + SEAL_Z + 0.5);
    }

    /**
     * Whether a block placed at {@code at} chars: on or over the Span and the Pit, or on the dais (docs/bosses/
     * 23-kaplan.md, the arena rule). The landing and the Bailey are free to build on.
     */
    public boolean chars(BlockPos at) {
        int dx = at.getX() - origin.getX(), dy = at.getY() - origin.getY(), dz = at.getZ() - origin.getZ();
        if (dy < FLOOR_BOTTOM || dy > FLOOR_TOP) return false;
        boolean pit = Math.abs(dx) <= PIT_HALF && dz <= PIT_SOUTH && dz >= bayNorth(KINGS_BAY);
        boolean dais = Math.abs(dx) <= DAIS_HALF && dz <= DAIS_SOUTH && dz >= DAIS_NORTH;
        return pit || dais;
    }

    /** A point of the deck on bay i, {@code dx} east of the Span's middle and {@code dz} south of the bay's. */
    public Vec3 onBay(int bay, double dx, double dz) {
        return new Vec3(x() + dx, walkY(), bayZ(bay) + dz);
    }

    /** The bay whose deck holds z, or -1 over a pier or off the Span. */
    public int bayAt(double z) {
        int dz = (int) Math.floor(z) - origin.getZ();
        for (int b = 0; b < BAYS; b++) {
            if (dz <= baySouth(b) && dz >= bayNorth(b)) return b;
        }
        return -1;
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
