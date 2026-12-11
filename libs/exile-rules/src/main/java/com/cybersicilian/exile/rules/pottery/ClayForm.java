package com.cybersicilian.exile.rules.pottery;

import static com.cybersicilian.exile.rules.pottery.ClayPattern.MAX_LAYERS;
import static com.cybersicilian.exile.rules.pottery.ClayPattern.bit;
import static com.cybersicilian.exile.rules.pottery.ClayPattern.inGrid;

/**
 * Clay being formed by hand on the ground (Act 0 pottery): a stack of voxel layers you add to and pinch away from,
 * worked against a {@link ClayPattern}. You work one layer at a time, from the bottom: the working layer is the lowest
 * one that differs from the pattern, new clay always goes on it, and it is what the ghost outline shows. A piece is
 * done when every layer matches exactly, extra clay included.
 *
 * <p>Clay is counted in voxels. One clay ball is {@link #VOXELS_PER_BALL} voxels, banked when the ball goes in; a
 * pinched voxel goes back to the bank. Broken up, the work hands back the bank plus what was laid, which is always
 * whole balls. Finished, a piece costs its voxels rounded to the nearest ball (at least one), and the rest of the
 * clay put in comes back: no piece loses more than half a ball to rounding (a crucible's 52 voxels cost 3 balls, not 4).
 */
public final class ClayForm {
    public static final int VOXELS_PER_BALL = 16;

    private final long[] layers = new long[MAX_LAYERS];
    private int banked;

    public ClayForm() {}

    public ClayForm(long[] saved, int banked) {
        for (int y = 0; y < Math.min(saved.length, MAX_LAYERS); y++) layers[y] = saved[y];
        this.banked = Math.max(0, banked);
    }

    public long[] layers() { return layers.clone(); }

    public long layer(int y) { return y >= 0 && y < MAX_LAYERS ? layers[y] : 0L; }

    public boolean get(int x, int y, int z) { return inGrid(x, z) && (layer(y) & bit(x, z)) != 0; }

    public int banked() { return banked; }

    public int voxels() {
        int n = 0;
        for (long l : layers) n += Long.bitCount(l);
        return n;
    }

    public boolean isEmpty() { return voxels() == 0; }

    /** Whole clay balls to hand back: bank plus laid clay, rounded down. */
    public int ballsBack() { return (banked + voxels()) / VOXELS_PER_BALL; }

    /** Whole balls a finished piece costs: its laid voxels to the nearest ball, at least one. */
    public int ballsCost() { return Math.max(1, (voxels() + VOXELS_PER_BALL / 2) / VOXELS_PER_BALL); }

    /** Clay balls handed back once the finished piece takes its cost: every ball put in, less {@link #ballsCost}. */
    public int ballsLeftOver() { return Math.max(0, ballsBack() - ballsCost()); }

    /** Banks one clay ball. */
    public void addBall() { banked += VOXELS_PER_BALL; }

    /** The lowest layer that differs from the pattern, or -1 when the piece matches. */
    public int workingLayer(ClayPattern pattern) {
        for (int y = 0; y < MAX_LAYERS; y++) if (layers[y] != pattern.layer(y)) return y;
        return -1;
    }

    public boolean matches(ClayPattern pattern) { return workingLayer(pattern) < 0; }

    /** Pattern cells of the layer still to fill: what the ghost outline draws. */
    public long missing(ClayPattern pattern, int y) { return pattern.layer(y) & ~layer(y); }

    /** Clay on the layer the pattern doesn't want: drawn as a mistake to pinch away. */
    public long extra(ClayPattern pattern, int y) { return layer(y) & ~pattern.layer(y); }

    /**
     * Stray clay on the working layer when every cell the pattern wants there is filled: the piece can't finish, and
     * no add helps, until it is pinched off (#2677). 0 when the layer still wants clay or holds no stray.
     */
    public long strayOnly(ClayPattern pattern) {
        int y = workingLayer(pattern);
        return y < 0 || missing(pattern, y) != 0 ? 0L : extra(pattern, y);
    }

    /** Result of an add. */
    public enum Add { ADDED, NEEDS_CLAY, OCCUPIED, OUTSIDE, DONE }

    /**
     * Adds a voxel at column (x, z) on the working layer. Needs a voxel in the bank; the caller banks a ball first
     * when this returns {@link Add#NEEDS_CLAY}.
     */
    public Add add(ClayPattern pattern, int x, int z) {
        if (!inGrid(x, z)) return Add.OUTSIDE;
        int y = workingLayer(pattern);
        if (y < 0) return Add.DONE;
        if ((layers[y] & bit(x, z)) != 0) return Add.OCCUPIED;
        if (banked <= 0) return Add.NEEDS_CLAY;
        layers[y] |= bit(x, z);
        banked--;
        return Add.ADDED;
    }

    /** The layer of the top voxel in column (x, z): the one a pinch there takes. -1 when the column is empty. */
    public int top(int x, int z) {
        if (!inGrid(x, z)) return -1;
        for (int y = MAX_LAYERS - 1; y >= 0; y--) if ((layers[y] & bit(x, z)) != 0) return y;
        return -1;
    }

    /** The layer an add at column (x, z) would lay clay on (the working layer, if that cell is free), else -1. */
    public int addLayer(ClayPattern pattern, int x, int z) {
        int y = pattern == null ? -1 : workingLayer(pattern);
        return y >= 0 && inGrid(x, z) && (layers[y] & bit(x, z)) == 0 ? y : -1;
    }

    /**
     * Pinches away the top voxel of column (x, z); the clay goes back to the bank. Returns the layer it came from,
     * or -1 when the column is empty.
     */
    public int pinch(int x, int z) {
        int y = top(x, z);
        if (y < 0) return -1;
        layers[y] &= ~bit(x, z);
        banked++;
        return y;
    }

    /** The height in layers of the work's outline: the working layer and everything laid below it, at least 1. */
    public int outlineLayers(ClayPattern pattern) {
        int top = 0;
        for (int y = 0; y < MAX_LAYERS; y++) if (layers[y] != 0) top = y + 1;
        int w = pattern == null ? -1 : workingLayer(pattern);
        return Math.max(1, Math.max(top, w + 1));
    }
}
