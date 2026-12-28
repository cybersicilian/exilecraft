package com.cybersicilian.exile_core.client.perf;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.renderer.texture.Stitcher;

/** Optional, mip-zero UI and effect atlases only. Keep vanilla dimensions and placements on any miss. */
public final class ShelfStitcher<T extends Stitcher.Entry> extends Stitcher<T> {
    private final int floorWidth, floorHeight;
    private List<Slot<T>> packed;
    private int width, height;

    public ShelfStitcher(int maximum, int floorWidth, int floorHeight) {
        super(maximum, maximum, 0);
        this.floorWidth = floorWidth;
        this.floorHeight = floorHeight;
    }

    private static final class Slot<T extends Stitcher.Entry> {
        final T sprite;
        int x, y;
        Slot(T sprite) { this.sprite = sprite; }
    }

    @Override public void stitch() {
        super.stitch();
        packed = null;
        int w = super.getWidth(), h = super.getHeight();
        if (w <= floorWidth && h <= floorHeight) return;
        var order = new ArrayList<Slot<T>>();
        super.gatherSprites((sprite, x, y) -> order.add(new Slot<>(sprite)));
        if (order.size() < 2) return;
        long area = 0;
        for (var slot : order) {
            if (slot.sprite.width() < 1 || slot.sprite.height() < 1) return;
            area += (long) slot.sprite.width() * slot.sprite.height();
        }
        if (area > (long) w * h / 2) return;
        var rows = new ArrayList<>(order);
        // Stable sort retains vanilla traversal order for equal-height rows.
        rows.sort(Comparator.comparingInt((Slot<T> s) -> s.sprite.height()).reversed());
        if (fit(rows, w, h / 2) || fit(rows, w / 2, h)) packed = order;
    }

    private boolean fit(List<Slot<T>> rows, int w, int h) {
        if (w < floorWidth || h < floorHeight) return false;
        int x = 0, y = 0, bottom = 0;
        for (var slot : rows) {
            int sw = slot.sprite.width(), sh = slot.sprite.height();
            if (sw > w) return false;
            if (x + sw > w) {
                x = 0;
                y = bottom;
            }
            if (y + sh > h) return false;
            slot.x = x;
            slot.y = y;
            x += sw;
            bottom = Math.max(bottom, y + sh);
        }
        width = w;
        height = h;
        return true;
    }

    @Override public int getWidth() { return packed == null ? super.getWidth() : width; }
    @Override public int getHeight() { return packed == null ? super.getHeight() : height; }
    @Override public void gatherSprites(Stitcher.SpriteLoader<T> loader) {
        if (packed == null) super.gatherSprites(loader);
        else for (var slot : packed) loader.load(slot.sprite, slot.x, slot.y);
    }
}
