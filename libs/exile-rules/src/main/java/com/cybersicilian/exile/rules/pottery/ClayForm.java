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
 * pinched voxel goes back to the bank. So what is handed back (on completion or when the work is broken up) is the
 * bank plus what was laid, in whole balls, and no clay is made or lost along the way.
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

    /** Clay balls left over once the finished piece takes its voxels. */
    public int ballsLeftOver() { return banked / VOXELS_PER_BALL; }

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

    /**
     * Pinches away the top voxel of column (x, z); the clay goes back to the bank. Returns the layer it came from,
     * or -1 when the column is empty.
     */
    public int pinch(int x, int z) {
        if (!inGrid(x, z)) return -1;
        for (int y = MAX_LAYERS - 1; y >= 0; y--) {
            if ((layers[y] & bit(x, z)) != 0) {
                layers[y] &= ~bit(x, z);
                banked++;
                return y;
            }
        }
        return -1;
    }

    /** The height in layers of the work's outline: the working layer and everything laid below it, at least 1. */
    public int outlineLayers(ClayPattern pattern) {
        int top = 0;
        for (int y = 0; y < MAX_LAYERS; y++) if (layers[y] != 0) top = y + 1;
        int w = pattern == null ? -1 : workingLayer(pattern);
        return Math.max(1, Math.max(top, w + 1));
    }
}
