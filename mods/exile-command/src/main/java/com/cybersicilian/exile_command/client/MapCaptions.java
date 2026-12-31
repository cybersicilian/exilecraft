package com.cybersicilian.exile_command.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** Sparse map annotations. Place important anchors first and keep text clear of controls and other labels.
 * Coordinates and dimensions use GUI pixels. A label is always tied to a visible anchor. */
final class MapCaptions {
    private static final int GAP = 2, REACH = 3;
    record Bounds(int x, int y, int w, int h) {
        boolean hits(Bounds b) {
            return x < b.x + b.w + GAP && b.x < x + w + GAP && y < b.y + b.h + GAP && b.y < y + h + GAP;
        }
        boolean contains(int px, int py) { return px >= x && py >= y && px < x + w && py < y + h; }
        int mid() { return y + h / 2; }
    }

    private final int width, height;
    private final List<Bounds> taken = new ArrayList<>();
    private final List<Bounds> controls = new ArrayList<>();

    MapCaptions(int width, int height) { this.width = width; this.height = height; }

    void reserve(int x, int y, int w, int h) {
        if (w > 0 && h > 0) controls.add(new Bounds(x, y, w, h));
    }

    /** A valid anchor stays on exposed ground even if a pane covers the geometric middle. */
    boolean exposed(int x, int y, int inset) {
        if (x < inset || x >= width - inset || y < inset || y >= height - inset) return false;
        for (var b : controls) {
            if (x >= b.x - inset && x < b.x + b.w + inset && y >= b.y - inset && y < b.y + b.h + inset) return false;
        }
        return true;
    }

    Optional<Bounds> centred(int x, int y, int w, int h) {
        return centred(x, y, w, h, b -> true);
    }

    Optional<Bounds> centred(int x, int y, int w, int h, Predicate<Bounds> allowed) {
        var b = new Bounds(x - w / 2, y - h / 2, w, h);
        if (w < 1 || h < 1 || b.x < GAP || b.y < GAP || b.x + w > width - GAP
                || b.y + h > height - GAP || controls.stream().anyMatch(b::hits)
                || taken.stream().anyMatch(b::hits) || !allowed.test(b)) return Optional.empty();
        taken.add(b);
        return Optional.of(b);
    }

    /** A sloped or adjoining district can leave more space to one side than the other.
     * Keep the marker inside the nameplate without ever moving it across a seam.
     */
    Optional<Bounds> anchored(int x,int y,int w,int h,Predicate<Bounds> allowed) {
        int span=w/2-Math.min(9,w/4);
        for (int step=0;step<=4;step++) {
            int dx=span*step/4;
            var b=centred(x+dx,y,w,h,allowed);
            if (b.isPresent()) return b;
            if (dx>0) {
                b=centred(x-dx,y,w,h,allowed);
                if (b.isPresent()) return b;
            }
        }
        return Optional.empty();
    }

    Optional<Bounds> at(int x, int y, int w, int h) {
        return at(x, y, w, h, b -> true);
    }

    Optional<Bounds> at(int x, int y, int w, int h, Predicate<Bounds> allowed) {
        if (x < 0 || x >= width || y < 0 || y >= height || w <= 0 || h <= 0
                || w + 2 * GAP > width || h + 2 * GAP > height) return Optional.empty();
        for (var panel : controls) if (panel.contains(x, y)) return Optional.empty();
        int left = Math.clamp(x - w / 2, GAP, width - w - GAP);
        for (int i = 0; i <= REACH * 2; i++) {
            int dy = ((i + 1) / 2) * (i % 2 == 0 ? 1 : -1) * (h + GAP);
            int top = y - h / 2 + dy;
            if (top < GAP || top + h > height - GAP) continue;
            // Keep the pointer within the nameplate. A visible anchor near a side panel can
            // still have a full name on its exposed side, with the same vertical leader.
            int low = Math.max(GAP, x - w + GAP), high = Math.min(x - GAP, width - w - GAP);
            for (int j = 0; j < 3; j++) {
                int at = j == 0 ? left : j == 1 ? low : high;
                if (j > 0 && (low > high || at == left)) continue;
                var b = new Bounds(at, top, w, h);
                if (controls.stream().anyMatch(b::hits) || taken.stream().anyMatch(b::hits)
                        || !allowed.test(b)) continue;
                taken.add(b);
                return Optional.of(b);
            }
        }
        return Optional.empty();
    }
}
