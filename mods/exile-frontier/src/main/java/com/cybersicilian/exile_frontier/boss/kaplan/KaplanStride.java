package com.cybersicilian.exile_frontier.boss.kaplan;

import net.minecraft.nbt.CompoundTag;

/**
 * How Kaplan stands on the Span (docs/bosses/23-kaplan.md, How he stands): by footfalls down the Span's middle, never
 * by pathfinding. Each foot is on a bay's deck, never on a pier or a gap. Striding, he straddles a pier, a foot on the
 * bay either side of it; before a heavy blow he plants, drawing his back foot up beside the front one, both feet on
 * one bay. A stride moves his back foot past his front one to the next bay toward where he is going, if that bay
 * stands. A foot moves over {@link #STEP} ticks (a plant over {@link #PLANT}); its bay counts from the moment it lifts.
 */
final class KaplanStride {
    /** Ticks a stride takes, from lift to footfall. */
    static final int STEP = 20;
    /** Ticks a plant takes: the back foot drawn up with a thud. */
    static final int PLANT = 15;
    /** His feet's x either side of the Span's middle: 5 wide, a 5-block gap between them, 8 of deck beside each. */
    static final double FOOT_X = 5.0;

    /** The bay under each foot: 0 left, 1 right. */
    private final int[] bay = {KaplanArena.KINGS_BAY, KaplanArena.KINGS_BAY};
    /** Where each foot is along z, and where a moving one is going. */
    private final double[] z = new double[2];
    private final double[] from = new double[2];
    private int moving = -1;
    private int left;
    private int total;
    /** His feet as a client draws them ({@link KaplanLegs#track}), so the server's leg hitboxes stand on the same legs. */
    final float[] drawn = new float[KaplanLegs.TRACK];

    /** Bays under his left and right feet. */
    int left() {
        return bay[0];
    }

    int right() {
        return bay[1];
    }

    boolean planted() {
        return bay[0] == bay[1];
    }

    /** Feet on bay i: 0, 1 or 2. */
    int feetOn(int b) {
        return (bay[0] == b ? 1 : 0) + (bay[1] == b ? 1 : 0);
    }

    boolean stepping() {
        return moving >= 0;
    }

    /** Where foot {@code foot} (0 left, 1 right) is along z now. */
    double footZ(int foot) {
        return z[foot];
    }

    /** Where he is along z: between his feet. */
    double z() {
        return (z[0] + z[1]) / 2.0;
    }

    /** Stands him at once with his left foot on bay {@code l} and his right on bay {@code r}. */
    void set(KaplanArena arena, int l, int r) {
        bay[0] = l;
        bay[1] = r;
        moving = -1;
        z[0] = arena.bayZ(l);
        z[1] = arena.bayZ(r);
    }

    /** Both feet on the King's Bay, where he kneels. */
    void kneel(KaplanArena arena) {
        set(arena, KaplanArena.KINGS_BAY, KaplanArena.KINGS_BAY);
    }

    /**
     * One stride toward bay {@code toward}, if he isn't over it already and the bay his foot would come down on stands.
     * Returns whether he set off.
     */
    boolean stride(SpanBays bays, int toward) {
        int lo = Math.min(bay[0], bay[1]), hi = Math.max(bay[0], bay[1]);
        if (stepping() || (toward >= lo && toward <= hi)) return false;
        boolean north = toward > hi;
        int to = north ? hi + 1 : lo - 1;
        if (!bays.standing(to)) return false;
        // The back foot moves: the one nearer where he came from (planted, the left leads).
        int foot = planted() ? 0 : (north ? (bay[0] == lo ? 0 : 1) : (bay[0] == hi ? 0 : 1));
        lift(foot, to, STEP);
        return true;
    }

    /**
     * The bay his next footfall {@code north} or south would come down on, striding as {@link #stride} does, or -1 past
     * the Span's end. Planted or straddling, it is the bay beyond his leading foot.
     */
    int next(boolean north) {
        int to = north ? Math.max(bay[0], bay[1]) + 1 : Math.min(bay[0], bay[1]) - 1;
        return to < 0 || to > KaplanArena.KINGS_BAY ? -1 : to;
    }

    /**
     * One footfall of a run ({@link KaplanAxe}'s Felling Run): the back foot past the front one onto the next bay
     * {@code north} or south, over {@code ticks}, if that bay stands. Returns whether he set off.
     */
    boolean step(SpanBays bays, boolean north, int ticks) {
        int to = next(north);
        if (stepping() || to < 0 || !bays.standing(to)) return false;
        int lo = Math.min(bay[0], bay[1]), hi = Math.max(bay[0], bay[1]);
        int foot = planted() ? 0 : (north ? (bay[0] == lo ? 0 : 1) : (bay[0] == hi ? 0 : 1));
        lift(foot, to, ticks);
        return true;
    }

    /** As {@link #plant}, over {@code ticks}: a run's last footfall. Returns whether a foot moved. */
    boolean plant(boolean south, int ticks) {
        if (planted() || stepping()) return false;
        int front = south ? Math.min(bay[0], bay[1]) : Math.max(bay[0], bay[1]);
        lift(bay[0] == front ? 1 : 0, front, ticks);
        return true;
    }

    /** Draws the back foot up beside the front one; the front is the bay toward the south if {@code south}. */
    void plant(boolean south) {
        if (planted() || stepping()) return;
        int front = south ? Math.min(bay[0], bay[1]) : Math.max(bay[0], bay[1]);
        lift(bay[0] == front ? 1 : 0, front, PLANT);
    }

    /** Both feet onto bay {@code b} at once (hauling a leg out after being brought low). */
    void plantOn(int b) {
        int foot = bay[0] == b ? 1 : 0;
        if (bay[foot] != b) lift(foot, b, PLANT);
    }

    /** Back onto the Span after a Climb: the northmost two standing bays side by side, else the northmost one. */
    boolean enter(KaplanArena arena, SpanBays bays) {
        for (int b = KaplanArena.KINGS_BAY; b > 0; b--) {
            if (bays.standing(b) && bays.standing(b - 1)) {
                set(arena, b - 1, b);
                return true;
            }
        }
        for (int b = KaplanArena.KINGS_BAY; b >= 0; b--) {
            if (bays.standing(b)) {
                set(arena, b, b);
                return true;
            }
        }
        return false;
    }

    private void lift(int foot, int to, int ticks) {
        bay[foot] = to;
        from[foot] = z[foot];
        moving = foot;
        left = total = ticks;
    }

    /** Moves a lifted foot on; returns the foot (0 left, 1 right) on the tick it comes down, else -1. */
    int tick(KaplanArena arena) {
        if (moving < 0) return -1;
        int foot = moving;
        double t = 1.0 - (double) --left / total;
        double eased = t * t * (3.0 - 2.0 * t);
        z[foot] = from[foot] + (arena.bayZ(bay[foot]) - from[foot]) * eased;
        if (left > 0) return -1;
        z[foot] = arena.bayZ(bay[foot]);
        moving = -1;
        return foot;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Left", bay[0]);
        tag.putInt("Right", bay[1]);
        return tag;
    }

    void load(CompoundTag tag, KaplanArena arena) {
        if (!tag.contains("Left")) {
            kneel(arena);
            return;
        }
        set(arena, clamp(tag.getInt("Left")), clamp(tag.getInt("Right")));
    }

    private static int clamp(int b) {
        return Math.max(0, Math.min(KaplanArena.KINGS_BAY, b));
    }
}
