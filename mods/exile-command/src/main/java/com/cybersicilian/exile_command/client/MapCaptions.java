package com.cybersicilian.exile_command.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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

    Optional<Bounds> at(int x, int y, int w, int h) {
        if (x < 0 || x >= width || y < 0 || y >= height || w <= 0 || h <= 0
                || w + 2 * GAP > width || h + 2 * GAP > height) return Optional.empty();
        for (var panel : controls) if (panel.contains(x, y)) return Optional.empty();
        int left = Math.clamp(x - w / 2, GAP, width - w - GAP);
        for (int i = 0; i <= REACH * 2; i++) {
            int dy = ((i + 1) / 2) * (i % 2 == 0 ? 1 : -1) * (h + GAP);
            var b = new Bounds(left, y - h / 2 + dy, w, h);
            if (b.y < GAP || b.y + h > height - GAP) continue;
            if (controls.stream().anyMatch(b::hits) || taken.stream().anyMatch(b::hits)) continue;
            taken.add(b);
            return Optional.of(b);
        }
        return Optional.empty();
    }
}
