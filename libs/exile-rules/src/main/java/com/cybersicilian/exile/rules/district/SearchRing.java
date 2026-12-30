package com.cybersicilian.exile.rules.district;

/** A bounded, near-first square spiral clipped to a disc. A caller can continue a survey on the next work pass. */
public final class SearchRing {
    public record Offset(int x, int z) {}

    private final int radius;
    private int ring, cursor;

    public SearchRing(int radius) {
        if (radius < 1 || radius > 1024) throw new IllegalArgumentException("Invalid search radius");
        this.radius = radius;
        ring = 1;
    }

    public Offset next() {
        for (;;) {
            int r = ring, side = cursor / (2 * r), step = cursor % (2 * r) - r;
            if (++cursor == 8 * r) {
                cursor = 0;
                if (++ring > radius) ring = 1;
            }
            if (r * r + step * step > radius * radius) continue;
            return switch (side) {
                case 0 -> new Offset(step, -r);
                case 1 -> new Offset(r, step);
                case 2 -> new Offset(-step, r);
                default -> new Offset(-r, -step);
            };
        }
    }
}
