package com.cybersicilian.primal.rules;

/**
 * Sculpting: work you add to and take from, such as clay formed by hand. A stack of voxel layers worked against a
 * {@link Voxels} pattern one layer at a time, from the bottom: the working layer is the lowest one that differs from
 * the pattern, new material always goes on it, and it is what the ghost outline shows. A piece is done when every
 * layer matches exactly, extra material included.
 *
 * <p>Material is counted in voxels. An item of stock (a clay ball) is banked as its voxels when it goes in; a voxel
 * taken back goes to the bank. So what is handed back (on completion or when the work is broken up) is the bank plus
 * what was laid, in whole items, and nothing is made or lost along the way.
 */
public final class Sculpt {
    /** The default voxels one item of stock is worth (a clay ball). */
    public static final int VOXELS_PER_ITEM = 16;

    private final long[] layers = new long[Voxels.MAX_LAYERS];
    private int banked;

    public Sculpt() {
    }

    public Sculpt(long[] saved, int banked) {
        for (int y = 0; y < Math.min(saved.length, Voxels.MAX_LAYERS); y++) {
            layers[y] = saved[y];
        }
        this.banked = Math.max(0, banked);
    }

    public long[] layers() {
        return layers.clone();
    }

    public long layer(int y) {
        return y >= 0 && y < Voxels.MAX_LAYERS ? layers[y] : 0L;
    }

    public boolean get(int x, int y, int z) {
        return Grid.has(layer(y), x, z);
    }

    public int banked() {
        return banked;
    }

    public int voxels() {
        int n = 0;
        for (long l : layers) {
            n += Long.bitCount(l);
        }
        return n;
    }

    public boolean isEmpty() {
        return voxels() == 0;
    }

    /** Whole items to hand back: bank plus laid material, rounded down. */
    public int itemsBack(int perItem) {
        return (banked + voxels()) / perItem;
    }

    /** Items left over once the finished piece takes its voxels. */
    public int itemsLeftOver(int perItem) {
        return banked / perItem;
    }

    /** Banks one item's worth of voxels. */
    public void bank(int voxels) {
        banked += voxels;
    }

    /** The lowest layer that differs from the pattern, or -1 when the piece matches. */
    public int workingLayer(Voxels pattern) {
        for (int y = 0; y < Voxels.MAX_LAYERS; y++) {
            if (layers[y] != pattern.layer(y)) {
                return y;
            }
        }
        return -1;
    }

    public boolean matches(Voxels pattern) {
        return workingLayer(pattern) < 0;
    }

    /** Pattern cells of the layer still to fill: what the ghost outline draws. */
    public long missing(Voxels pattern, int y) {
        return pattern.layer(y) & ~layer(y);
    }

    /** Material on the layer the pattern doesn't want: drawn as a mistake to take away. */
    public long extra(Voxels pattern, int y) {
        return layer(y) & ~pattern.layer(y);
    }

    /** Result of an add. */
    public enum Add { ADDED, NEEDS_STOCK, OCCUPIED, OUTSIDE, DONE }

    /**
     * Adds a voxel at column (x, z) on the working layer. Needs a voxel in the bank; the caller banks an item first
     * when this returns {@link Add#NEEDS_STOCK}.
     */
    public Add add(Voxels pattern, int x, int z) {
        if (!Grid.inGrid(x, z)) {
            return Add.OUTSIDE;
        }
        int y = workingLayer(pattern);
        if (y < 0) {
            return Add.DONE;
        }
        if ((layers[y] & Grid.bit(x, z)) != 0) {
            return Add.OCCUPIED;
        }
        if (banked <= 0) {
            return Add.NEEDS_STOCK;
        }
        layers[y] |= Grid.bit(x, z);
        banked--;
        return Add.ADDED;
    }

    /** Takes away the top voxel of column (x, z) back to the bank. Returns its layer, or -1 for an empty column. */
    public int take(int x, int z) {
        if (!Grid.inGrid(x, z)) {
            return -1;
        }
        int y = Voxels.top(layers, x, z);
        if (y < 0) {
            return -1;
        }
        layers[y] &= ~Grid.bit(x, z);
        banked++;
        return y;
    }

    /** The height in layers of the work's outline: the working layer and everything laid below it, at least 1. */
    public int outlineLayers(Voxels pattern) {
        int top = 0;
        for (int y = 0; y < Voxels.MAX_LAYERS; y++) {
            if (layers[y] != 0) {
                top = y + 1;
            }
        }
        int w = pattern == null ? -1 : workingLayer(pattern);
        return Math.max(1, Math.max(top, w + 1));
    }
}
